package studio.app.debug

import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.app.BootResult
import studio.app.MINI_ID
import studio.app.SessionHolder
import studio.app.TestGraph
import studio.app.TestPacks
import studio.engine.session.SessionStatus
import studio.engine.vm.Vm
import studio.engine.world.EpisodeKey
import studio.engine.world.Status
import studio.engine.world.World
import studio.testkit.TestDispatchers
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

internal class DebugRobotTest {
    @Test
    fun scriptedLaunchDrivesTheRealSessionToItsEnding() =
        runTest {
            val packs = TestPacks()
            val graph = TestGraph(TestDispatchers(testScheduler).dispatchers, packs).graph
            val holder = SessionHolder(graph, this)
            try {
                val boot = assertIs<BootResult.Ready>(holder.open(MINI_ID))
                val season =
                    boot.pack.manifest.seasons
                        .first()
                val key = EpisodeKey(MINI_ID, season.id, season.episodes.first().number)
                val episode = checkNotNull(packs.episode(key).getOrNull())
                val model = WorldProbe(episode, Vm.run(episode, World.start(boot.pack, episode)))
                val status = model.play(boot.session, RobotPolicy.FIRST, SEED)
                val frame = boot.session.state.value
                assertNull(frame.lastRejection)
                assertEquals(SessionStatus.EPISODE_ENDED, status)
                assertEquals(Status.ENDED, model.step.world.status)
                assertEquals(model.step.world.seq, frame.view.revealed)
            } finally {
                holder.close()
            }
        }
}

private const val SEED = 1L
