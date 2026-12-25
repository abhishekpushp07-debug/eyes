package studio.app

import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.TitleId
import studio.platform.AssetPackSource
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.TestDispatchers
import studio.ui.hub.BootProblem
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
    fun rejectedTitlesHaveTheirOwnActionsAndRetryReadsTheShelfAgain() =
        runTest {
            val dispatchers = TestDispatchers(testScheduler).dispatchers
            val valid = TestPacks()
            val incompatible = TitleId("future")
            val missing = TitleId("unfinished")
            val rejected =
                linkedMapOf(
                    incompatible to ProblemCode.PACK_ENGINE_TOO_OLD,
                    missing to ProblemCode.ASSET_MISSING,
                )
            val reads = mutableListOf<TitleId>()
            val packs =
                object : PackSource by valid {
                    override suspend fun titles(): List<TitleId> = rejected.keys.toList() + MINI_ID

                    override suspend fun title(id: TitleId): Outcome<TitlePack> {
                        reads += id
                        val issue = rejected[id] ?: return valid.title(id)
                        return Outcome.Err(listOf(Problem(issue, Severity.ERROR, "Rejected test title")))
                    }
                }
            val graph = TestGraph(dispatchers, packs).graph
            val host = RootHost(graph, backgroundScope, null)
            val bridge = host.hubSource(Startup(graph).load(null))
            val shelf = assertIs<HubState.Ready>(bridge.load())
            assertEquals(listOf(MINI_ID), shelf.titles.map { it.id })
            assertEquals(
                mapOf(incompatible to BootProblem.UPDATE, missing to BootProblem.RETRY),
                shelf.unavailable.associate { it.id to it.problem },
            )
            assertEquals(listOf(incompatible, missing, MINI_ID), reads)

            rejected.remove(missing)
            val retry = assertIs<HubState.Ready>(bridge.load())
            assertEquals(listOf(incompatible), retry.unavailable.map { it.id })
            assertEquals(listOf(incompatible, missing, MINI_ID, incompatible, MINI_ID), reads)
        }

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
