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
        System.out.appendLine("Mini states=${result.states} ops=${metrics.executed} jumps=${metrics.branches.size}")
    }
}
