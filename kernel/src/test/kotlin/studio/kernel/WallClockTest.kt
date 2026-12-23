package studio.kernel

import org.junit.Test
import studio.testkit.FakeWallClock
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class WallClockTest {
    @Test
    fun pacingIgnoresWallClockCorrections() {
        val fake = FakeWallClock()
        val clock: WallClock = fake
        fake.advanceBy(DELAY)
        assertEquals(DELAY, clock.monotonicMs())
        assertEquals(DELAY, clock.epochMs())
        fake.setEpochMs(RESET)
        assertEquals(RESET, clock.epochMs())
        assertEquals(DELAY, clock.monotonicMs())
    }

    @Test
    fun rejectsBackwardsTimeAndAtomicOverflow() {
        val fake = FakeWallClock(calendarMs = Long.MAX_VALUE)
        assertFailsWith<IllegalArgumentException> { fake.advanceBy(-DELAY) }
        assertFailsWith<ArithmeticException> { fake.advanceBy(DELAY) }
        assertEquals(RESET, fake.monotonicMs())
        assertEquals(Long.MAX_VALUE, fake.epochMs())
    }

    private companion object {
        const val DELAY = 1_500L
        const val RESET = 0L
    }
}
