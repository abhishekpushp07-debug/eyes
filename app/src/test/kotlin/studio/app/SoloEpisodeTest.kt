package studio.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.save.SaveFile
import studio.engine.session.SessionStatus
import studio.engine.world.Carry
import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonState
import studio.engine.world.Stats
import studio.testkit.TestDispatchers
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class SoloEpisodeTest {
    @Test
    fun soloBootOpensTheNextEpisodeAndKeepsTheFinishedResult() =
        runTest {
            val packs = TestPacks()
            val graph = TestGraph(TestDispatchers(testScheduler).dispatchers, packs).graph
            val result = EpisodeResult(Carry(), Stats())
            val version = packs.installed(MINI_ID).manifest.version
            val slot = graph.store(MINI_ID)
            val save = SaveFile(MINI_ID, version, SeasonState().record(result))
            assertNotNull(slot.save(save).getOrNull())
            val owner = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext.job))
            val host = RootHost(graph, owner, null, solo = MINI_ID)
            try {
                host.start(null)
                val route = host.state.first { it !is RootState.Booting }
                val frame = assertIs<RootState.InTitle>(route).session.state.value
                assertEquals(SECOND, frame.episode.episode)
                assertEquals(SessionStatus.PLAYING, frame.status)
                val disk = assertNotNull(slot.load().getOrNull())
                assertEquals(SECOND, disk.current?.key?.episode)
                assertEquals(result, disk.season.results.single())
            } finally {
                host.destroy()
                owner.coroutineContext.job.join()
            }
        }

    private companion object {
        const val SECOND = 2
    }
}
