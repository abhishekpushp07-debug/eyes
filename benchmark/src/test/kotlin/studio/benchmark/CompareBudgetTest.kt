package studio.benchmark

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

internal class CompareBudgetTest {
    @Test
    fun noMissingMetricsOrMoreThanTwoWindowFrames() {
        val budget = CompareBudget.REFERENCE
        assertFalse(budget.accepts(emptyList(), PEAK, WINDOW))
        assertFalse(budget.accepts(listOf(Double.NaN), PEAK, WINDOW))
        assertFalse(budget.accepts(listOf(ON_TIME), PEAK.inc(), WINDOW))
        assertTrue(budget.accepts(listOf(ON_TIME), PEAK, WINDOW))
    }

    @Test
    fun floorAllowsTwoLateFramesAndReferenceNone() {
        assertFalse(CompareBudget.REFERENCE.accepts(listOf(LATE), PEAK, WINDOW))
        assertTrue(CompareBudget.FLOOR.accepts(listOf(LATE, LATE), PEAK, WINDOW))
        assertFalse(CompareBudget.FLOOR.accepts(listOf(LATE, LATE, LATE), PEAK, WINDOW))
    }

    private companion object {
        const val ON_TIME = 0.0
        const val LATE = 0.01
        const val WINDOW = 65536L
        const val PEAK = 131072L
    }
}
