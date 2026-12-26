package studio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

internal class DisturbancePlanTest {
    private val checkpoints = (INITIAL until TRACE_LENGTH).associateWith { Breakpoint.entries.getOrNull(it) }

    @Test
    fun stableUnderReorderingWithEveryRequiredInterruption() {
        val plan = disturbancePlan(SEED, checkpoints)
        assertEquals(plan, disturbancePlan(SEED, checkpoints.entries.reversed().associate { it.toPair() }))
        assertNotEquals(plan, disturbancePlan(ALTERNATE, checkpoints))
        assertEquals(REQUIRED, plan.size)
        assertEquals(Disturbance.entries.toSet(), plan.values.toSet())
        assertEquals(Breakpoint.entries.toSet(), plan.keys.mapNotNull { checkpoints[it] }.toSet())
    }

    @Test
    fun missingReferenceStateCannotBeManufactured() {
        assertThrows(IllegalArgumentException::class.java) { disturbancePlan(SEED, checkpoints - INITIAL) }
    }

    @Test
    fun onlyAnUnconsumedRecreationAtThePlayedInputCanRunEarly() {
        val last = TRACE_LENGTH.dec()
        val plan = mapOf(INITIAL to Disturbance.ROTATE, last to Disturbance.RECREATE)
        assertTrue(plan.canRestoreBeforeNotice(last, last, TRACE_LENGTH, setOf(INITIAL)))
        assertFalse(plan.canRestoreBeforeNotice(last, last, TRACE_LENGTH, setOf(last)))
        assertFalse(plan.canRestoreBeforeNotice(last, last.dec(), TRACE_LENGTH, emptySet()))
        assertFalse(plan.canRestoreBeforeNotice(INITIAL, INITIAL, TRACE_LENGTH, emptySet()))
        assertFalse(plan.canRestoreBeforeNotice(last.dec(), last.dec(), TRACE_LENGTH, emptySet()))
    }

    @Test
    fun theLastCommitCannotTakeTheFirstMandatoryCheckpoint() {
        val plan = mapOf(TRACE_LENGTH to Disturbance.RECREATE)
        assertFalse(plan.canRestoreBeforeNotice(TRACE_LENGTH, TRACE_LENGTH, TRACE_LENGTH, emptySet()))
    }

    private companion object {
        const val SEED = 1L
        const val ALTERNATE = 2L
        const val INITIAL = 0
        const val TRACE_LENGTH = 96
        const val REQUIRED = 40
    }
}
