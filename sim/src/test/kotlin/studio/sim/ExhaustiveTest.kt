package studio.sim

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ExhaustiveTest {
    @Test
    fun visitsAConvergingCycleOnceAndReportsBudgetExactly() {
        val graph = mapOf(ZERO to listOf(ONE, TWO), ONE to listOf(ZERO, THREE), TWO to listOf(THREE, FOUR))
        val search =
            Exhaustive<Int, Int, Int, String>(
                hash = { it },
                ending = { if (it == THREE || it == FOUR) "end" else null },
                moves = { graph[it].orEmpty() },
                apply = { _, next -> next },
            )
        val report = search.explore(ZERO, FIVE)
        assertEquals(FIVE, report.states)
        assertEquals(TWO, report.endings["end"])
        assertEquals(TWO, report.maximumDepth)
        assertEquals(ZERO, report.stuck)
        assertFalse(report.budgetExceeded)
        assertTrue(search.explore(ZERO, FOUR).budgetExceeded)
    }

    @Test
    fun longPathsAndInvalidEdgesDoNotHideADeadEnd() {
        val search =
            Exhaustive<Int, Int, Int, String>(
                hash = { it },
                ending = { null },
                moves = { if (it == DEPTH) emptyList() else listOf(it + ONE, -ONE) },
                apply = { _, next -> next.takeIf { it >= ZERO } },
            )
        val report = search.explore(ZERO, STATE_COUNT)
        assertEquals(ONE, report.stuck)
        assertEquals(DEPTH, report.faults)
        assertEquals(DEPTH, report.maximumDepth)
    }
}

private const val DEPTH = 5000
private const val FIVE = 5
private const val FOUR = 4
private const val ONE = 1
private const val STATE_COUNT = 5001
private const val THREE = 3
private const val TWO = 2
private const val ZERO = 0
