package studio.app

import org.junit.Test
import studio.engine.vm.Input
import kotlin.test.assertEquals

private const val RIDE = 10
private const val REASON = 13
private const val ALTERNATE = 1
private const val FIFTH_INDEX = 4
private const val PAGE_COUNT = 5

internal class SeasonPlansTest {
    @Test
    fun fiveFreshHistoriesSettleTheirExactEligibleSets() {
        for (path in SeasonPath.entries) {
            val plans = SeasonPlans(EpisodeOne(), path).plans
            assertEquals(SEASON_LENGTH, plans.size)
            assertEquals(PAGE_COUNT, plans.sumOf { it.pages.size })
            check(plans.all { it.done })
            if (path == SeasonPath.CUE) {
                plans.first().requireChoice(RIDE, ALTERNATE)
                plans.first().requireChoice(REASON, ALTERNATE)
            }
            for ((index, option) in path.selections) plans[FIFTH_INDEX].requireChoice(index, option)
            val answers = plans.sumOf { it.coverage(path).answered }
            System.out.appendLine("history=$path answers=$answers")
        }
    }

    private fun SliceTwin.requireChoice(
        index: Int,
        option: Int,
    ) {
        val choices = inputs.filterIsInstance<Input.Choose>()
        assertEquals(option, choices.single { it.interaction == index }.option)
    }
}
