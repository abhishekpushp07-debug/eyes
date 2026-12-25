package studio.platform

import android.content.Context
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import studio.engine.session.catalog
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.Hash
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.TitleId
import studio.script.model.CanonicalJson
import studio.script.model.CatalogEntry
import studio.script.model.TitleManifest
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.TestDispatchers
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.FutureTask
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
public class AssetPackSourceRoboTest {
    @Test
    public fun realCatalogAndFirstEpisodeAreVerifiedInBothBundledTitles(): Unit =
        runTest {
            val app = RuntimeEnvironment.getApplication()
            val dispatchers = TestDispatchers(testScheduler).dispatchers
            val source = AssetPackSource(app, dispatchers, release = false)
            val release = AssetPackSource(app, dispatchers, release = true)
            val titles = source.titles()
            val expected =
                Fixtures
                    .read("script/model/src/test/fixtures/catalog-ids.txt")
                    .lines()
                    .filter(String::isNotBlank)
                    .sorted()
                    .map(::TitleId)
            assertEquals(expected, titles)
            val catalog = assertNotNull(source.catalog().getOrNull())
            assertEquals(titles, catalog.map { it.id })
            for (id in expected) {
                assertContains(titles, id)
                val title = assertNotNull(source.title(id).getOrNull())
                val key = firstEpisode(title)
                val episode = assertNotNull(source.episode(key).getOrNull())
                assertEquals(id, episode.header.title)
                assertEquals(FIRST, episode.header.episode)
                assertTrue(episode.header.contentHash.isNotEmpty())
                assertEquals(
                    ProblemCode.PACK_DEVELOPMENT,
                    release
                        .title(id)
                        .problemsOrEmpty()
                        .first()
                        .code,
                )
            }
            assertIs<Outcome.Err>(source.title(TitleId("../other")))
        }

    @Test
    public fun catalogRevealsOnlyReachedDaysFromTheSameSelection(): Unit =
        runTest {
            val app = RuntimeEnvironment.getApplication()
            val source = AssetPackSource(app, TestDispatchers(testScheduler).dispatchers, release = false)
            val installed = assertNotNull(source.catalog().getOrNull())
            for (entry in installed) {
                val first = entry.seasons.first()
                val episode = first.episodes.first()
                val visible = source.episodeDates(entry, FIRST)
                assertEquals(setOf(episode.id), visible.keys)
                assertTrue(source.episodeDates(entry, ZERO).isEmpty())
                val key = EpisodeKey(entry.id, first.id, episode.number)
                val pack = assertNotNull(source.episode(key).getOrNull())
                assertEquals(pack.header.date.format(), visible[episode.id])
            }
        }

    @Test
    public fun optionalDaysNeverRequireEpisodeFilesOrMixInstalledAndBundledCatalogs(): Unit =
        runTest {
            val app = RuntimeEnvironment.getApplication()
            val source = AssetPackSource(app, TestDispatchers(testScheduler).dispatchers, release = false)
            val bundled = assertNotNull(source.title(MINI).getOrNull())
            val count = bundled.catalog.seasons.sumOf { it.episodes.size }
            val days = ByteArray(count * Int.SIZE_BYTES)
            install(app, bundled, days)
            val updated = assertNotNull(source.title(MINI).getOrNull())
            assertTrue(source.episodeDates(bundled.catalog, FIRST).isEmpty())
            assertEquals(count, source.episodeDates(updated.catalog, count).size)
            assertIs<Outcome.Err>(source.episode(firstEpisode(updated)))

            val calendarFile = File(app.filesDir, "titles/mini/catalog.days")
            calendarFile.writeBytes(days.copyOf().also { it[FIRST] = FIRST.toByte() })
            val damaged = assertNotNull(source.title(MINI).getOrNull())
            assertTrue(source.episodeDates(damaged.catalog, count).isEmpty())
            assertTrue(calendarFile.delete())
            val missing = assertNotNull(source.title(MINI).getOrNull())
            assertTrue(source.episodeDates(missing.catalog, count).isEmpty())
        }

    @Test
    public fun digestGuardsAnEpisodeAcrossAnInstall(): Unit =
        runTest {
            val app = RuntimeEnvironment.getApplication()
            val source = AssetPackSource(app, TestDispatchers(testScheduler).dispatchers, release = false)
            val pack = assertNotNull(source.title(MINI).getOrNull())
            val key = firstEpisode(pack)
            val hashes = assertNotNull(source.digests(MINI).getOrNull())
            assertEquals(pack.manifest.seasons.sumOf { it.episodes.size }, hashes.size)
            val expected = hashes.getValue(key)
            val bytes = app.assets.open("titles/mini/${key.packPath}").use { it.readBytes() }
            assertEquals(Hash.sha256(bytes), expected)
            assertNotNull(source.episode(key, expected).getOrNull())
            val wrong = source.episode(key, Hash.sha256(DATA))
            assertEquals(ProblemCode.PACK_HASH_MISMATCH, wrong.problemsOrEmpty().first().code)
            install(app, pack)
            val stale = source.episode(key, expected)
            assertEquals(ProblemCode.PACK_HASH_MISMATCH, stale.problemsOrEmpty().first().code)
            assertIs<Outcome.Err>(source.digests(MINI))
        }

    @Test
    public fun deliveredTitleWinsAsOneUnitAndChecksAssetsBeforeServing(): Unit =
        runTest {
            val app = RuntimeEnvironment.getApplication()
            val source = AssetPackSource(app, TestDispatchers(testScheduler).dispatchers, release = false)
            val bundled = assertNotNull(source.title(MINI).getOrNull())
            val local = install(app, bundled)
            val updated = assertNotNull(source.title(MINI).getOrNull())
            assertEquals(bundled.manifest.version.inc(), updated.manifest.version)
            assertTrue(source.episodeDates(updated.catalog, FIRST).isEmpty())
            assertEquals(updated.catalog, source.catalog().getOrNull()?.first { it.id == MINI })
            assertIs<Outcome.Err>(source.episode(firstEpisode(bundled)))
            assertIs<Outcome.Err>(source.openAsset(MINI, CLIP))
            local.writeBytes(DATA.reversedArray())
            assertIs<Outcome.Err>(read(source))
            local.writeBytes(DATA)
            assertContentEquals(DATA, read(source).getOrNull())
            local.writeBytes(DATA.copyOf(FIRST))
            assertIs<Outcome.Err>(read(source))
            File(app.filesDir, "titles/mini/title.pack").writeBytes(DATA)
            assertEquals(bundled, source.title(MINI).getOrNull())
        }

    @Test
    public fun depthSidecarRequiresTheBaseSlugAndMatchingEdition(): Unit =
        runTest {
            val app = RuntimeEnvironment.getApplication()
            val source = AssetPackSource(app, TestDispatchers(testScheduler).dispatchers, release = false)
            val bundled = assertNotNull(source.title(MINI).getOrNull())
            val data = install(app, bundled)
            data.writeBytes(DATA)
            val task =
                FutureTask(
                    Callable {
                        val hash = Hash.sha256(DATA)
                        assertIs<Outcome.Err>(source.openAsset(MINI, AssetId("${CLIP.value}.depth")))
                        assertIs<Outcome.Err>(source.openDepth(MINI, AssetId("../wall"), hash))
                        assertIs<Outcome.Err>(source.openDepth(MINI, CLIP, Hash.sha256(DATA.reversedArray())))
                        source.openDepth(MINI, CLIP, hash).map { it.use { input -> input.readBytes() } }
                    },
                )
            Thread(task).start()
            assertContentEquals(DATA, task.get().getOrNull())
        }

    private fun firstEpisode(pack: TitlePack): EpisodeKey =
        EpisodeKey(
            pack.manifest.id,
            pack.manifest.seasons
                .first()
                .id,
            FIRST,
        )

    private fun read(source: AssetPackSource): Outcome<ByteArray> {
        val task = FutureTask(Callable { source.openAsset(MINI, CLIP).map { it.use { input -> input.readBytes() } } })
        Thread(task).start()
        return task.get()
    }

    private fun install(
        app: Context,
        bundled: TitlePack,
        days: ByteArray? = null,
    ): File {
        val original = bundled.manifest
        val version = original.version.inc()
        val manifest = TitleManifest(MINI, original.name, version, original.engineApi, seasons = original.seasons)
        val hash = Hash.sha256(DATA).hex
        val changed =
            bundled.copy(
                manifest = manifest,
                catalog = CatalogEntry.from(manifest),
                assets = mapOf(CLIP.value to hash, "${CLIP.value}.depth" to hash),
            )
        val destination = File(app.filesDir, "titles/mini")
        File(destination, "assets").mkdirs()
        val title = changed.encode()
        File(destination, "title.pack").writeBytes(title)
        if (days != null) File(destination, "catalog.days").writeBytes(days)
        val index =
            buildJsonObject {
                put("title", MINI.value)
                put("version", version)
                put("engineApi", manifest.engineApi)
                put(
                    "files",
                    buildJsonArray {
                        add(entry("title.pack", title))
                        add(entry("assets/$hash", DATA))
                        if (days != null) add(entry("catalog.days", days))
                    },
                )
            }
        File(destination, "index.json").writeBytes(CanonicalJson.encode(JsonObject.serializer(), index))
        return File(destination, "assets/$hash")
    }

    private fun entry(
        path: String,
        bytes: ByteArray,
    ) = buildJsonObject {
        put("path", path)
        put("size", bytes.size)
        put("sha256", Hash.sha256(bytes).hex)
    }

    private companion object {
        val MINI = TitleId("mini")
        val CLIP = AssetId("clip")
        val DATA = "sample asset".encodeToByteArray()
        const val ZERO = 0
        const val FIRST = 1
    }
}
