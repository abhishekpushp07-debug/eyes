package studio.benchmark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal class EffectsBudgetTest {
    @Test
    fun compareNearestRankPercentileAndRejectMissingMeasurements() {
        val on = LongArray(COUNT) { LIMIT }
        val off = LongArray(COUNT) { BASE }
        on[on.lastIndex] = Long.MAX_VALUE
        val reference = EffectsBudget.REFERENCE
        assertNull(reference.compare(longArrayOf(), off))
        val result = requireNotNull(reference.compare(on, off))
        assertTrue(result.passes)
        assertEquals(LIMIT - BASE, result.differenceNs)
        on[on.lastIndex.dec()] = LIMIT.inc()
        assertFalse(requireNotNull(reference.compare(on, off)).passes)
        assertTrue(requireNotNull(EffectsBudget.FLOOR.compare(on, off)).passes)
    }

    private companion object {
        const val COUNT = 20
        const val LIMIT = 8_300_000L
        const val BASE = 8_000_000L
    }
}
