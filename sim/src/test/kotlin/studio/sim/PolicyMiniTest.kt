package studio.sim

import org.junit.Test
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.Rng
import kotlin.test.assertTrue

internal class PolicyMiniTest {
    @Test
    fun weightedVisitsCompleteTheActualMiniOptionTableEarlier() {
        val weighted = visits(true)
        val uniform = visits(false)
        System.out.appendLine("Mini coverage weighted=$weighted random=$uniform")
        assertTrue(weighted < uniform)
    }

    private fun visits(weighted: Boolean): Int {
        val data = LocalSimulation.mini
        val pack = data.episodes.first()
        val keys = pack.interactions.sumOf { it.options.size }
        val visits = mutableMapOf<OptionKey, Int>()
        val start = World.start(data.title, pack)
        val bot = VmRun(pack, data.title.manifest.vocab)
        for (run in FIRST..BUDGET) {
            val policy = if (weighted) Weighted<Input>(visits) else Random()
            val trace = bot.play(start, policy, Rng(run.toLong()))
            check(trace.stop == Stop.ENDED)
            trace.picks.forEach { (key, count) -> visits.merge(key, count, Int::plus) }
            if (visits.size == keys) return run
        }
        error("Mini options not covered within $BUDGET runs")
    }

    private companion object {
        const val FIRST = 1
        const val BUDGET = 1000
    }
}
