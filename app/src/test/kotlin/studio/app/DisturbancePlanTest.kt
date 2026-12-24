package studio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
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

    private companion object {
        const val SEED = 1L
        const val ALTERNATE = 2L
        const val INITIAL = 0
        const val TRACE_LENGTH = 96
        const val REQUIRED = 40
    }
}
