package studio.kernel

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CurveTest {
    @Test
    fun staysMonotonicAndBoundedEvenAtExtremeGaps() {
        var last = FLOOR
        for (minutes in START..WEEK) {
            val wait = pause(minutes)
            assertTrue(wait in last..CEILING)
            last = wait
        }
        assertEquals(FLOOR, pause(START))
        assertEquals(FLOOR, pause(-HOUR))
        assertEquals(CEILING, pause(Long.MAX_VALUE))
        assertTrue(pause(MINUTE) > FLOOR)
        assertTrue(pause(MINUTE) < pause(HOUR))
        assertTrue(pause(HOUR) < HOUR * pause(MINUTE))
    }

    @Test
    fun invertsAMappingIncludingDescendingRanges() {
        for (i in START..HOUR) {
            val mapped = Curve.remap(i.toDouble(), LOW, HIGH, HIGH, LOW)
            assertEquals(i.toDouble(), Curve.remap(mapped, HIGH, LOW, LOW, HIGH), EPSILON)
        }
        assertEquals(LOW, Curve.inverseLerp(HIGH, HIGH, LOW))
        assertEquals(LOW, Curve.smoothstep(LOW, HIGH, -HIGH))
        assertEquals(MID, Curve.smoothstep(LOW, HIGH, HIGH * MID))
        assertEquals(UNIT, Curve.smoothstep(LOW, HIGH, HIGH + HIGH))
    }

    private fun pause(minutes: Long): Long = Curve.compressGap(minutes, FLOOR, CEILING, SCALE)

    private companion object {
        const val START = 0L
        const val MINUTE = 1L
        const val HOUR = 60L
        const val WEEK = 10_080L
        const val FLOOR = 200L
        const val CEILING = 2_000L
        const val SCALE = 250.0
        const val LOW = 0.0
        const val MID = 0.5
        const val HIGH = 60.0
        const val UNIT = 1.0
        const val EPSILON = 1e-12
    }
}
