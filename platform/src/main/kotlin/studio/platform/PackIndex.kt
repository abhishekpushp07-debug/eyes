package studio.platform

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.engine.world.EpisodeKey
import studio.kernel.ContentHash
import studio.kernel.Hash
import studio.kernel.TitleId
import studio.script.model.TitleManifest
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.time.LocalDate

internal data class PackEntry(
    val size: Int,
    val hash: ContentHash,
) {
    init {
        require(size >= ZERO)
    }
}

internal class PackIndex private constructor(
    val version: Int,
    val engineApi: Int,
    private val entries: Map<String, PackEntry>,
) {
    fun asset(hash: ContentHash): PackEntry? = entries["assets/${hash.hex}"]?.takeIf { it.hash == hash }

    fun holds(path: String): Boolean = path in entries

    fun digest(key: EpisodeKey): ContentHash? = entries[key.packPath]?.hash

    fun digests(manifest: TitleManifest): Map<EpisodeKey, ContentHash> =
        buildMap {
            for (season in manifest.seasons) {
                for (episode in season.episodes) {
                    val key = EpisodeKey(manifest.id, season.id, episode.number)
                    val digest = requireNotNull(digest(key))
                    require(put(key, digest) == null)
                }
            }
        }

    /** A missing companion denotes a legacy installation. Never fall back to a different directory. */
    fun catalogDays(
        count: Int,
        open: (String) -> InputStream,
    ): List<LocalDate> {
        val days = entries[CATALOG_DAYS] ?: return emptyList()
        require(days.size == count * Int.SIZE_BYTES)
        val buffer = ByteBuffer.wrap(pack(CATALOG_DAYS, open))
        return List(count) {
            LocalDate.ofEpochDay(buffer.int.toLong()).also { date ->
                require(date.year in FIRST_YEAR..LAST_YEAR)
            }
        }
    }

    fun pack(
        path: String,
        open: (String) -> InputStream,
    ): ByteArray {
        val entry = requireNotNull(entries[path])
        val data = open(path).use { it.bounded() }
        if (data.size != entry.size || Hash.sha256(data) != entry.hash) throw PackIntegrityFailure()
        return data
    }

    companion object {
        fun read(
            id: TitleId,
            open: (String) -> InputStream,
        ): PackIndex {
            val bytes = open("index.json").use { it.bounded() }
            val root = Json.parseToJsonElement(bytes.decodeToString(throwOnInvalidSequence = true)).jsonObject
            require(root.getValue("title").jsonPrimitive.content == id.value)
            val entries = mutableMapOf<String, PackEntry>()
            for (element in root.getValue("files").jsonArray) {
                val file = element.jsonObject
                val path = file.getValue("path").jsonPrimitive.content
                val size = file.getValue("size").jsonPrimitive.int
                val hash = ContentHash(file.getValue("sha256").jsonPrimitive.content)
                require(entries.put(path, PackEntry(size, hash)) == null)
            }
            return PackIndex(
                root.getValue("version").jsonPrimitive.int,
                root.getValue("engineApi").jsonPrimitive.int,
                entries,
            )
        }
    }
}

internal fun InputStream.bounded(limit: Int = MAX_PACK): ByteArray {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var count = read(buffer)
    while (count >= ZERO) {
        if (bytes.size() + count > limit) throw IOException("Oversized pack")
        bytes.write(buffer, ZERO, count)
        count = read(buffer)
    }
    return bytes.toByteArray()
}

internal class PackIntegrityFailure : IOException()

internal val EpisodeKey.packPath: String
    get() = "${season.value}/e${episode.toString().padStart(DIGITS, '0')}.pack"

/**
 * `earlier/1/s1/e02/<structure hash>.pack` is the episode as the build before this one had it, `earlier/2` as the one
 * before that. Somebody who is in the middle of it when the build changes finishes it there.
 */
internal fun EpisodeKey.earlierPaths(structure: String): List<String> =
    (ONE_BUILD..TWO_BUILDS).map { "earlier/$it/${packPath.removeSuffix(".pack")}/$structure.pack" }

private const val ONE_BUILD = 1
private const val TWO_BUILDS = 2
private const val CATALOG_DAYS = "catalog.days"
private const val FIRST_YEAR = 1
private const val LAST_YEAR = 9999
private const val DIGITS = 2
private const val ZERO = 0
private const val MAX_PACK = 4 * 1024 * 1024
