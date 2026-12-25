package studio.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Test
import studio.app.debug.WorldProbe
import studio.engine.vm.Vm
import studio.engine.world.EpisodeKey
import studio.engine.world.World
import studio.kernel.SeasonId
import studio.testkit.TestDispatchers
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

internal class KillTestRunnerTest {
    private val packs = TestPacks()

    @Test
    fun killDuringAnUnsavedRevealAndKeepPlayingPastTheOldLimit() =
        runTest {
            val graph = TestGraph(TestDispatchers(testScheduler), packs).graph
            val inputs = mutableMapOf<Int, String>()
            var killedAt = NONE
            assertFailsWith<Killed> {
                play(graph, fresh = true) { event, count, hash, seq ->
                    if (event == "NEXT") inputs[count] = hash
                    if (event == "BEFORE" && count > NONE && seq > graph.savedReveal()) {
                        assertEquals(inputs[count], hash)
                        killedAt = count
                        throw Killed()
                    }
                }
            }
            var restored = NONE
            play(graph, fresh = false) { event, count, hash, _ ->
                if (event == "AFTER") restored = count
                if (event == "NEXT") inputs[count] = hash
                assertEquals(inputs[count], hash)
            }
            assertEquals(killedAt, restored)
            assertTrue(inputs.size > OLD_LIMIT)
        }

    private suspend fun TestScope.play(
        graph: AppGraph,
        fresh: Boolean,
        observe: (String, Int, String, Int) -> Unit,
    ) {
        val process = Job(coroutineContext[Job])
        try {
            val scope = CoroutineScope(coroutineContext + process)
            val title = packs.installed(MINI_ID)
            val key = EpisodeKey(MINI_ID, SeasonId("s1"), FIRST)
            val pack = checkNotNull(packs.episode(key).getOrNull())
            val session = checkNotNull(graph.session(MINI_ID).open(scope, title).getOrNull())
            val robot = WorldProbe(pack, Vm.run(pack, World.start(title, pack)))
            withTimeout(PLAY_MS) { robot.playUntilKilled(session, fresh, observe) }
        } finally {
            process.cancelAndJoin()
        }
    }

    private fun AppGraph.savedReveal(): Int = checkNotNull(store(MINI_ID).load().getOrNull()?.current).director.revealed

    private class Killed : Exception()
}

private const val NONE = 0
private const val FIRST = 1
private const val OLD_LIMIT = 5
private const val PLAY_MS = 180_000L
