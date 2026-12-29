package studio.platform

import android.content.Context
import android.os.Looper
import kotlinx.coroutines.withContext
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.AppDispatchers
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.kernel.EpisodeId
import studio.kernel.Outcome
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.platform.seal.TitleSeal
import studio.script.model.CatalogEntry
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.script.model.seal.Door
import studio.script.model.seal.Invitation
import studio.script.model.seal.SealStatement
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.lang.ref.WeakReference
import java.security.MessageDigest
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/** Select a complete title directory. Never mix a downloaded episode with a bundled title or asset. */
public class AssetPackSource(
    context: Context,
    private val dispatchers: AppDispatchers,
    private val release: Boolean,
    private val seal: TitleSeal = TitleSeal.of(context.applicationContext),
) : PackSource {
    private val app = context.applicationContext
    private val folders = TitleFolders(app, release, seal)
    private val calendars = ConcurrentHashMap<TitleId, Calendar>()
    private val verified = ConcurrentHashMap<AssetVersion, Boolean>()

    override suspend fun titles(): List<TitleId> =
        withContext(dispatchers.io) {
            val local =
                File(app.filesDir, ROOT)
                    .listFiles()
                    .orEmpty()
                    .filter { it.isDirectory }
                    .map { it.name }
            val bundled = bundledTitles()
            (local + bundled).distinct().sorted().mapNotNull { TitleId.of(it).getOrNull() }
        }

    // The generated list is authoritative, including an intentionally empty selection.
    private fun bundledTitles(): List<String> =
        try {
            app.assets
                .open("$ROOT/catalog")
                .bufferedReader()
                .use { it.readLines() }
        } catch (_: IOException) {
            legacyDirectories()
        }

    private fun legacyDirectories(): List<String> =
        try {
            app.assets
                .list(ROOT)
                .orEmpty()
                .filterNot { it == "catalog" }
        } catch (_: IOException) {
            emptyList()
        }

    override suspend fun title(id: TitleId): Outcome<TitlePack> =
        withContext(dispatchers.io) {
            folders.select(id).map { source ->
                val entry = source.title.catalog
                val count = entry.seasons.sumOf { it.episodes.size }
                val days = checked { Outcome.Ok(source.index.catalogDays(count, source.open)) }.getOrNull().orEmpty()
                calendars[id] = Calendar(entry, days)
                source.title
            }
        }

    /** The build of a title that waits for its invitation. Nothing when it opens, is broken or is not here. */
    public suspend fun lock(id: TitleId): SealStatement? =
        withContext(dispatchers.io) {
            folders.lock(id)
        }

    /**
     * Lets a player in. The phone keeps the key of his door and not the invitation, so the next build knows him. What is
     * [agreed] is done before the door counts as open. The right code stays right when the door is open already.
     */
    public suspend fun admit(
        id: TitleId,
        invitation: Invitation,
        agreed: suspend (Door) -> Unit = {},
    ): Boolean =
        withContext(dispatchers.io) {
            val statement = folders.lock(id) ?: folders.seal(id) ?: return@withContext false
            val key = statement.admit(invitation) ?: return@withContext false
            val door = statement.door(invitation.door) ?: return@withContext false
            agreed(door)
            seal.doors.keep(id, door, key)
            true
        }

    /** Whether this app trusts a studio at all. False in every public build. */
    public val sealed: Boolean get() = seal.stands

    /** True when he was in before and this phone can no longer read the key of his door. */
    public fun lost(id: TitleId): Boolean = seal.doors.lost(id)

    /** Takes the key of his door away: the title waits for an invitation again. True when nothing of it is left. */
    public suspend fun dismiss(id: TitleId): Boolean = withContext(dispatchers.io) { seal.doors.forget(id) }

    /** Takes every key of every door away, for a build that has no doors any more. */
    public suspend fun dismissAll(): Boolean = withContext(dispatchers.io) { seal.doors.forgetAll() }

    /** The door through which a player came in here. Nothing in a build that has no doors, as every public one. */
    public suspend fun door(id: TitleId): Door? = withContext(dispatchers.io) { folders.door(id) }

    /** A small file that a build carries beside its title, such as the writer's replies. Mostly there is none. */
    public suspend fun beside(
        id: TitleId,
        name: String,
    ): ByteArray? =
        withContext(dispatchers.io) {
            val source = folders.select(id).getOrNull()?.takeIf { it.index.holds(name) }
            source?.let { checked { Outcome.Ok(it.index.pack(name, it.open)) } }?.getOrNull()
        }

    /** Only expose reached dates from the exact catalog selected on the IO dispatcher. */
    public fun episodeDates(
        entry: CatalogEntry,
        through: Int,
    ): Map<EpisodeId, String> {
        val calendar = calendars[entry.id] ?: return emptyMap()
        if (calendar.entry.get() !== entry || calendar.days.isEmpty()) return emptyMap()
        val episodes = entry.seasons.flatMap { it.episodes }
        if (episodes.distinctBy { it.id }.size != episodes.size) return emptyMap()
        return buildMap {
            episodes.take(through.coerceAtLeast(ZERO)).forEachIndexed { index, episode ->
                val date = calendar.days[index]
                put(episode.id, StoryDate(date.year, date.monthValue, date.dayOfMonth).format())
            }
        }
    }

    /** Index digests refer to the exact compressed bytes in the selected directory. No episodes are opened. */
    public suspend fun digests(id: TitleId): Outcome<Map<EpisodeKey, ContentHash>> =
        withContext(dispatchers.io) {
            folders.select(id).flatMap { source -> checked { Outcome.Ok(source.index.digests(source.title.manifest)) } }
        }

    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> = readEpisode(key, null)

    public suspend fun episode(
        key: EpisodeKey,
        expected: ContentHash,
    ): Outcome<EpisodePack> = readEpisode(key, expected)

    /** Only the index says which editions there are, so a save can never name a file. */
    override suspend fun earlier(
        key: EpisodeKey,
        structure: String,
    ): EpisodePack? =
        withContext(dispatchers.io) {
            val source = folders.select(key.title).getOrNull() ?: return@withContext null
            val path = key.earlierPaths(structure).firstOrNull(source.index::holds) ?: return@withContext null
            checked { source.read(key, path) }.getOrNull()
        }

    private fun TitleSource.read(
        key: EpisodeKey,
        path: String,
    ): Outcome<EpisodePack> {
        val expected = PackExpectation(key.title, key.season, key.episode, title.cast, release)
        return PackReader.read(index.pack(path, open), expected)
    }

    private suspend fun readEpisode(
        key: EpisodeKey,
        digest: ContentHash?,
    ): Outcome<EpisodePack> =
        withContext(dispatchers.io) {
            if (key.episode <= ZERO || SeasonId.of(key.season.value).getOrNull() == null) return@withContext missing()
            folders.select(key.title).flatMap { source ->
                if (digest != null && digest != source.index.digest(key)) return@flatMap mismatch()
                checked { source.read(key, key.packPath) }
            }
        }

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Outcome<InputStream> = readAsset(title, asset, null)

    /** Resolve a fresh stream only while the selected edition still names the expected bytes. */
    public fun openAsset(
        title: TitleId,
        asset: AssetId,
        expected: ContentHash,
    ): Outcome<InputStream> = readAsset(title, asset, expected)

    /** The compiler gives a paired map a dotted key. Only the verified base id comes from the caller. */
    public fun openDepth(
        title: TitleId,
        image: AssetId,
        expected: ContentHash,
    ): Outcome<InputStream> = readAsset(title, image, expected, depth = true)

    private fun readAsset(
        title: TitleId,
        asset: AssetId,
        expected: ContentHash?,
        depth: Boolean = false,
    ): Outcome<InputStream> {
        if (Looper.myLooper() == Looper.getMainLooper() || AssetId.of(asset.value).getOrNull() == null) return missing()
        return folders.select(title).flatMap { source ->
            val key = if (depth) "${asset.value}.depth" else asset.value
            val name = source.title.assets[key] ?: return@flatMap missing()
            if (expected != null && expected.hex != name) return@flatMap mismatch()
            checked { source.stream(ContentHash(name)) }
        }
    }

    private fun TitleSource.stream(hash: ContentHash): Outcome<InputStream> {
        val entry = index.asset(hash) ?: return missing()
        val path = "assets/${hash.hex}"
        val version = AssetVersion(title.manifest.id, hash, installed?.let { File(it, path).lastModified() })
        // Each piece of a sealed film proves itself when it is read. To read all of it before would delay its first picture.
        val proven = seal?.sealed == true && entry.size > LARGE
        verified.computeIfAbsent(version) {
            open(path).use { input ->
                require(input.available() == entry.size)
                if (proven) return@computeIfAbsent true
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var count = input.read(buffer)
                while (count > ZERO) {
                    digest.update(buffer, ZERO, count)
                    count = input.read(buffer)
                }
                require(digest.digest().toHexString() == hash.hex)
                true
            }
        }
        val stream = open(path)
        try {
            if (stream.available() == entry.size) return Outcome.Ok(stream)
        } catch (error: IOException) {
            stream.close()
            throw error
        }
        stream.close()
        return missing()
    }

    private class Calendar(
        entry: CatalogEntry,
        val days: List<LocalDate>,
    ) {
        val entry = WeakReference(entry)
    }

    private data class AssetVersion(
        val title: TitleId,
        val hash: ContentHash,
        val modified: Long?,
    )

    private companion object {
        const val ZERO = 0

        /** Pictures and voices are small enough to be proven whole before anybody sees them. */
        const val LARGE = 4 * 1024 * 1024
    }
}
