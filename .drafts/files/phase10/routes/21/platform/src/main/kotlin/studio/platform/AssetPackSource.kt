package studio.platform

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Looper
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.kernel.Hash
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import kotlin.coroutines.CoroutineContext

/** Select a whole installation. Episodes and assets from different versions must never be mixed. */
public class AssetPackSource internal constructor(
    context: Context,
    private val io: CoroutineContext,
    private val release: Boolean,
) : PackSource {
    public constructor(context: Context, io: CoroutineContext) :
        this(context, io, context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == NONE)

    private val assets = context.assets
    private val files = context.applicationContext.filesDir
    private val installed by lazy { File(files.canonicalFile, TITLES) }
    private val verified = mutableSetOf<String>()

    override suspend fun titles(): List<TitleId> =
        withContext(io) {
            val bundled =
                try {
                    assets.list(TITLES).orEmpty()
                } catch (_: IOException) {
                    emptyArray()
                }
            (installed.list().orEmpty().toList() + bundled)
                .distinct()
                .sorted()
                .mapNotNull { TitleId.of(it).getOrNull() }
                .filter { choose(it) != null }
        }

    override suspend fun title(id: TitleId): Outcome<TitlePack> =
        withContext(io) {
            read(id) { it.title(id, release) }
        }

    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
        withContext(io) {
            read(key.title) { copy ->
                require(SeasonId.of(key.season.value).getOrNull() != null && key.episode > NONE)
                val number = key.episode.toString().padStart(DIGITS, '0')
                copy.title(key.title, release).flatMap { title ->
                    val expected = PackExpectation(key.title, key.season, key.episode, title.cast, release)
                    PackReader.read(copy.pack("${key.season.value}/e$number.pack"), expected)
                }
            }
        }

    /** The synchronous port is for worker callers. The stream belongs to the caller. */
    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Outcome<InputStream> {
        if (Looper.myLooper() == Looper.getMainLooper()) return failure(ProblemCode.ASSET_INVALID)
        return read(title) { copy ->
            copy.title(title, release).flatMap { pack ->
                val digest = pack.assets[asset.value] ?: return@flatMap failure(ProblemCode.ASSET_MISSING)
                copy.asset(ContentHash(digest), verified)
            }
        }
    }

    public suspend fun openOnIo(
        title: TitleId,
        asset: AssetId,
    ): Outcome<InputStream> = withContext(io) { openAsset(title, asset) }

    private fun <T> read(
        id: TitleId,
        block: (Installation) -> Outcome<T>,
    ): Outcome<T> =
        try {
            val selected = choose(id)
            if (selected != null) block(selected) else failure(ProblemCode.PACK_NOT_A_PACK)
        } catch (_: IOException) {
            failure(ProblemCode.ASSET_MISSING)
        } catch (_: IllegalArgumentException) {
            failure(ProblemCode.PACK_INVARIANT)
        } catch (_: JSONException) {
            failure(ProblemCode.PACK_INVARIANT)
        }

    private fun choose(id: TitleId): Installation? {
        if (TitleId.of(id.value).getOrNull() == null) return null
        val directory = File(installed, id.value)
        val local =
            installation(id, LOCAL) { path ->
                val file = File(directory, path)
                require(file.canonicalFile == file.absoluteFile)
                file.inputStream()
            }
        val bundled = installation(id, BUNDLED) { path -> assets.open("$TITLES/${id.value}/$path") }
        return listOfNotNull(local, bundled).maxByOrNull { it.version }
    }

    private fun installation(
        id: TitleId,
        origin: String,
        open: (String) -> InputStream,
    ): Installation? =
        try {
            val index = JSONObject(open(INDEX).bufferedReader().use { it.readText() })
            val version = index.getInt("version")
            require(index.getString("title") == id.value && version > NONE)
            val records = index.getJSONArray("files")
            val files =
                (NONE until records.length()).associate { item ->
                    val record = records.getJSONObject(item)
                    record.getString("path") to Record(record.getLong("size"), record.getString("sha256"))
                }
            require(files.size == records.length() && TITLE in files)
            Installation(version, "$origin/${id.value}/$version", files, open)
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: JSONException) {
            null
        }
}

private data class Record(
    val size: Long,
    val hash: String,
)

private class Installation(
    val version: Int,
    private val identity: String,
    private val files: Map<String, Record>,
    private val open: (String) -> InputStream,
) {
    fun title(
        id: TitleId,
        release: Boolean,
    ): Outcome<TitlePack> =
        PackReader.readTitle(pack(TITLE), id, release).flatMap {
            if (it.manifest.version == version) Outcome.Ok(it) else failure(ProblemCode.PACK_INVARIANT)
        }

    fun pack(path: String): ByteArray {
        val record = requireNotNull(files[path])
        val bytes = open(path).use { it.readBytes() }
        require(bytes.size.toLong() == record.size && Hash.sha256(bytes).hex == record.hash)
        return bytes
    }

    fun asset(
        hash: ContentHash,
        verified: MutableSet<String>,
    ): Outcome<InputStream> {
        val path = "assets/${hash.hex}"
        val record = files[path] ?: return failure(ProblemCode.ASSET_MISSING)
        if (record.hash != hash.hex) return failure(ProblemCode.ASSET_INVALID)
        val key = "$identity/$path"
        synchronized(verified) {
            if (key !in verified) {
                if (open(path).use { it.digest() } != hash.hex) return failure(ProblemCode.PACK_HASH_MISMATCH)
                verified.add(key)
            }
        }
        val stream = open(path)
        // Both AssetInputStream and FileInputStream report the remaining length of these local files.
        if (stream.available().toLong() == record.size) return Outcome.Ok(stream)
        stream.close()
        return failure(ProblemCode.ASSET_INVALID)
    }
}

private fun InputStream.digest(): String {
    val hash = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = read(buffer)
        if (count < NONE) break
        hash.update(buffer, NONE, count)
    }
    return hash.digest().toHexString()
}

private fun failure(code: ProblemCode): Outcome.Err =
    Outcome.Err(listOf(Problem(code, Severity.ERROR, "Invalid title data")))

private const val TITLES = "titles"
private const val TITLE = "title.pack"
private const val INDEX = "index.json"
private const val LOCAL = "private"
private const val BUNDLED = "bundled"
private const val DIGITS = 2
private const val NONE = 0
