package studio.sim

import org.junit.Test
import studio.engine.world.Carry
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class MiniExplorationTest {
    @Test
    fun everyFirstEpisodeStateReachesAnEnd() {
        val data = LocalSimulation.mini
        val explorer = MiniRoutes(data.title, data.episodes.first())
        val result = explorer.explore(Carry())
        val metrics = explorer.report()
        assertEquals(setOf(Stop.ENDED), explorer.stops)
        assertTrue(metrics.full)
        val matrix = CarryMatrix()
        for (carry in explorer.carries) {
            matrix.record(FIRST, CarryKey(carry.flags, carry.inventory.pins.keys, carry.meters))
        }
        assertEquals(MINI_CARRIES, matrix.summary(FIRST).distinct)
        System.out.appendLine("Mini states=${result.states} ops=${metrics.executed} jumps=${metrics.branches.size}")
    }
}

private const val FIRST = 1
private const val MINI_CARRIES = 8
