package studio.app

import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.platform.AssetPackSource
import studio.testkit.Fixtures
import studio.testkit.TestDispatchers
import studio.ui.hub.HubState
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class HubCatalogDatesTest {
    @Test
    fun aSavedEpisodeRevealsOnlyReachedDatesAndResetHidesThemAgain() =
        runTest {
            val dispatchers = TestDispatchers(testScheduler).dispatchers
            val packs = AssetPackSource(RuntimeEnvironment.getApplication(), dispatchers, release = false)
            val graph = TestGraph(dispatchers, packs).graph
            val host = RootHost(graph, backgroundScope, null)
            val id = referenceId()
            installCatalog(id)
            val bridge = host.hubSource(Startup(graph).load(null))
            val first = assertIs<HubState.Ready>(bridge.load()).titles.first { it.id == id }
            assertTrue(first.episodes.size > SECOND)
            assertEquals(setOf(first.episodes.first().id), first.dates.keys)

            // Only test setup decodes an episode, to build a real slot with its content and structure hashes.
            val key =
                EpisodeKey(
                    id,
                    first.entry.seasons
                        .first()
                        .id,
                    SECOND,
                )
            val pack = assertNotNull(TestPacks(listOf(id)).episode(key).getOrNull())
            val position =
                CurrentEpisode(key, pack.header.contentHash, pack.header.structureHash, totalOps = pack.ops.size)
            val store = graph.store(id)
            assertIs<Outcome.Ok<Unit>>(store.save(SaveFile(id, first.entry.version, current = position)))
            val current = assertIs<HubState.Ready>(bridge.load()).titles.first { it.id == id }
            assertEquals(SECOND, current.progress.currentEpisode)
            assertEquals(
                current.episodes
                    .take(SECOND)
                    .map { it.id }
                    .toSet(),
                current.dates.keys,
            )
            assertEquals(pack.header.date.format(), current.dates[current.episodes[SECOND.dec()].id])
            store.clear()
            val reset = assertIs<HubState.Ready>(bridge.load()).titles.first { it.id == id }
            assertEquals(first.dates, reset.dates)
        }

    /** Install only catalog data. The hub must display dates even without an episode file. */
    private fun installCatalog(id: TitleId) {
        val directory = File(RuntimeEnvironment.getApplication().filesDir, "titles/${id.value}")
        directory.mkdirs()
        for (file in listOf("index.json", "title.pack", "catalog.days")) {
            File(directory, file).writeBytes(Fixtures.bytes("build/titles/${id.value}/$file"))
        }
    }

    private companion object {
        const val SECOND = 2
    }
}
