package studio.app.walk

import studio.sim.walk.Beginning
import studio.sim.walk.CarriedOn
import studio.sim.walk.Road
import studio.sim.walk.WalkPlan
import kotlin.test.Test
import kotlin.test.assertNotEquals

/** The second evening of the practice title, after the two first evenings that have least in common. */
internal class CarriedOnWalkTest : WalkCase() {
    @Test fun `the second evening goes on from one first evening`() = goesOn { it.first }

    @Test fun `and from the one that has least in common with it`() = goesOn { it.second }

    private fun goesOn(from: (Pair<Beginning, Beginning>) -> Beginning) =
        stage {
            val (first, second) = it.season().map(WalkPlan::pack)
            val farthest = CarriedOn.farthest(CarriedOn.beginnings(it.title.pack, listOf(first)))
            assertNotEquals(farthest.first.before, farthest.second.before)
            val plan = WalkPlan.of(it.title.pack, second, Road.Best, from(farthest).before)
            it.play(listOf(plan), atStop = listOf(WalkSave(it.player)))
        }
}
