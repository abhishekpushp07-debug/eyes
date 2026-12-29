package studio.surfaces.timeline

import org.junit.Test
import studio.kernel.Rng
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LaneAxisTest {
    @Test
    fun theHeldMinuteStaysUnderTheFingers() {
        var axis = LaneAxis.whole(NIGHT)
        val finger = Dice(SEED)
        var held = axis.minute(MIDDLE)
        var at = MIDDLE
        var worst = START
        repeat(PINCHES) {
            val next = finger.between(FINGER, HEIGHT - FINGER)
            axis = axis.spread(at, next, finger.between(NARROWER, WIDER))
            worst = maxOf(worst, abs(axis.y(held) - next))
            // Every tenth time the fingers lift and take another minute.
            if (it % LIFT == TURN) {
                axis = axis.settled()
                held = axis.minute(next)
            }
            at = next
        }
        assertTrue(worst * DENSITY < HALF_PIXEL, "moved $worst dp")
    }

    @Test
    fun ticksNeverStandCloserThanALineOfText() {
        for (height in listOf(SMALL, HEIGHT, TALL)) {
            for (line in listOf(LINE, LARGE_LINE, HUGE_LINE)) {
                val zooms = everyZoom(LaneAxis.whole(DAYS.copy(height = height)))
                for (axis in zooms) {
                    assertTrue(axis.tick(line) * axis.scale >= maxOf(line, NEAREST), "$line at ${axis.scale}")
                    assertTrue(axis.tickInk(line) in HALF..FULL)
                }
                assertTrue(zooms.map { it.tick(line) }.toSet().containsAll(NAMED_TICKS), "$height $line")
            }
        }
    }

    private fun everyZoom(far: LaneAxis): List<LaneAxis> =
        generateSequence(far) { axis -> axis.spread(START, START, FINE).takeIf { it.scale > axis.scale } }.toList()

    @Test
    fun theViewStopsAFingerBeyondBothEnds() {
        for (axis in listOf(LaneAxis.whole(NIGHT), LaneAxis.whole(NIGHT).step(MIDDLE, nearer = true))) {
            val above = axis.pan(FAR)
            val below = axis.pan(-FAR)
            assertEquals(FINGER, above.y(NIGHT.first), NEAR)
            assertEquals(HEIGHT - FINGER, below.y(NIGHT.last), NEAR)
            assertEquals(above, above.pan(MIDDLE))
            assertEquals(below, below.pan(-MIDDLE))
        }
    }

    @Test
    fun aWholeDayAndOneMinuteAreTheTwoEnds() {
        val far = LaneAxis.whole(DAYS)
        assertEquals(DAY, far.bottom - far.top, NEAR)
        var close = far
        repeat(ENOUGH) { close = close.step(MIDDLE, nearer = true) }
        assertEquals(FINGER, close.scale)
        assertEquals(close, close.step(MIDDLE, nearer = true))
        repeat(ENOUGH) { close = close.step(MIDDLE, nearer = false) }
        assertEquals(far.scale, close.scale)
    }

    @Test
    fun aStepGoesInAtTheFinger() {
        val axis = LaneAxis.whole(NIGHT)
        val nearer = axis.step(MIDDLE, nearer = true)
        assertTrue(nearer.scale > axis.scale)
        assertEquals(axis.minute(MIDDLE), nearer.minute(MIDDLE), NEAR)
        val half = axis.toward(nearer, HALF)
        assertEquals(axis.minute(MIDDLE), half.minute(MIDDLE), NEAR)
        assertTrue(half.scale > axis.scale && half.scale < nearer.scale)
        val far = nearer.pan(FAR)
        assertEquals(listOf(nearer.top, far.top), listOf(nearer.toward(far, START).top, nearer.toward(far, FULL).top))
    }

    @Test
    fun aStepFromTheLastThingStaysInsideTheNight() {
        val last = LaneAxis.whole(NIGHT).step(MIDDLE, nearer = true).pan(-FAR)
        val farther = last.step(START, nearer = false)
        assertEquals(farther.settled(), farther)
    }

    @Test
    fun aTurnedPhoneKeepsTheMinuteInTheMiddleAndNeverShowsLessThanItCould() {
        val axis = LaneAxis.whole(NIGHT).step(MIDDLE, nearer = true)
        val low = axis.within(NIGHT.copy(height = SMALL))
        assertEquals(axis.scale, low.scale)
        assertEquals(axis.minute(MIDDLE), low.minute(SMALL * HALF), NEAR)
        val tall = NIGHT.copy(height = TALL)
        assertEquals(LaneAxis.whole(tall), LaneAxis.whole(NIGHT).within(tall))
    }

    @Test
    fun aNightOfOneThingStandsInTheMiddle() {
        val axis = LaneAxis.whole(NightReach(NIGHT.first, NIGHT.first, HEIGHT))
        assertEquals(MIDDLE, axis.y(NIGHT.first), NEAR)
        assertEquals(axis, axis.pan(FAR))
    }

    @Test
    fun theToolOpensOnAStretchWithRoomAroundIt() {
        val axis = LaneAxis.near(NIGHT, NIGHT.first + HOUR, NIGHT.first + HOUR + HOUR)
        val (above, under) = axis.y(NIGHT.first + HOUR) to HEIGHT - axis.y(NIGHT.first + HOUR + HOUR)
        assertEquals(above, under, NEAR)
        assertTrue(above >= FINGER)
    }

    private class Dice(
        seed: Long,
    ) {
        private var rng = Rng(seed)

        fun between(
            low: Double,
            high: Double,
        ): Double {
            val (part, next) = rng.nextInt(FINENESS)
            rng = next
            return low + (high - low) * part / FINENESS
        }
    }

    private companion object {
        const val SEED = 7L
        const val START = 0.0
        const val FULL = 1.0
        const val HEIGHT = 600.0
        const val SMALL = 420.0
        const val TALL = 820.0
        const val HALF = 0.5
        const val MIDDLE = HEIGHT * HALF
        const val FIRST = 29_000_000.0
        const val HOUR = 60.0
        const val DAY = 1_440.0
        const val HOURS = 6
        const val NIGHTS = 3
        const val FAR = 1_000_000.0
        const val NEAR = 0.000_1
        const val NEAREST = 24.0
        const val LINE = 16.0
        const val LARGE_LINE = 24.0
        const val HUGE_LINE = 32.0
        const val FINE = 1.03
        const val NARROWER = 0.6
        const val WIDER = 1.7
        const val PINCHES = 200
        const val LIFT = 10
        const val TURN = 0
        const val DENSITY = 3.5
        const val HALF_PIXEL = HALF
        const val ENOUGH = 12
        const val FINENESS = 10_000
        const val ONE = 1
        const val FIVE = 5
        const val QUARTER = 15
        val NIGHT = NightReach(FIRST, FIRST + HOUR * HOURS, HEIGHT)
        val DAYS = NightReach(FIRST, FIRST + DAY * NIGHTS, HEIGHT)
        val NAMED_TICKS = listOf(ONE, FIVE, QUARTER, HOUR.toInt())
    }
}
