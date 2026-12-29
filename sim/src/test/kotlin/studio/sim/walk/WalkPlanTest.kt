package studio.sim.walk

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.World
import studio.sim.LocalSimulation
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class WalkPlanTest {
    private val practice = LocalSimulation.mini
    private val roads = listOf(Road.Best, Road.WrongFirst, Road.Seeded(SEED))

    @Test
    fun `a road is the same twice and ends where a replay of its answers ends`() {
        for (road in roads) {
            val plans = season(road)
            assertEquals(practice.episodes.size, plans.size)
            for ((plan, again) in plans.zip(season(road))) {
                assertEquals(plan.opening, again.opening)
                assertEquals(plan.beats, again.beats)
                val start = World.start(plan.title, plan.pack, plan.before)
                val replay = Replayer.replay(plan.pack, start, Journal(plan.beats.map { it.input }.toPersistentList()))
                assertEquals(plan.beats.last().after, assertIs<ReplayResult.Finished>(replay).step.stand())
            }
        }
    }

    @Test
    fun `the story is told further with every beat, and a wrong answer makes the road longer`() {
        for (plan in season(Road.WrongFirst)) {
            val told = listOf(plan.opening.told) + plan.beats.map { it.after.told }
            assertEquals(told.sorted(), told)
        }
        assertTrue(season(Road.WrongFirst).sumOf { it.beats.size } > season(Road.Best).sumOf { it.beats.size })
    }

    private fun season(road: Road): List<WalkPlan> {
        val first = WalkPlan.of(practice.title, practice.episodes.first(), road)
        return practice.episodes.drop(FIRST).runningFold(first) { plan, episode -> plan.next(episode) }
    }

    private companion object {
        const val SEED = 7L
        const val FIRST = 1
    }
}
