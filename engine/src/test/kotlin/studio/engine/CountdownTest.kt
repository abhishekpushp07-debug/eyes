package studio.engine

import studio.engine.director.Countdown
import studio.engine.director.TimePolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class CountdownTest {
    @Test
    fun extendedGivesThreeTimesTheTimeAndUntimedNeverEnds() {
        val clock = Countdown(FUSE)
        assertEquals(FUSE, clock.remaining(TimePolicy.Standard))
        assertEquals(FUSE * 3, clock.total(TimePolicy.Extended))
        assertTrue(clock.spend(FUSE, TimePolicy.Standard).spent)
        assertFalse(clock.spend(FUSE * 3 - 1, TimePolicy.Extended).spent)
        assertTrue(clock.spend(FUSE * 3, TimePolicy.Extended).spent)
        assertEquals(clock, clock.spend(Long.MAX_VALUE, TimePolicy.Untimed))
    }

    @Test
    fun aChangeOfPolicyInTheMiddleLosesNothing() {
        var clock = Countdown(FUSE)
        repeat(FUSE.toInt()) { ms ->
            assertFalse(clock.spent)
            // One long millisecond, then two short ones: a third and two thirds of the written one.
            clock = clock.spend(1L, TimePolicy.Extended).spend(2L, TimePolicy.Extended)
            assertEquals(FUSE - ms - 1, clock.remaining(TimePolicy.Standard))
        }
        assertTrue(clock.spent)
    }

    @Test
    fun aClockThatStillHasAThirdOfAMillisecondShowsTime() {
        val last = Countdown(1L).spend(2L, TimePolicy.Extended)
        assertEquals(1L, last.remaining(TimePolicy.Standard))
        assertEquals(1L, last.remaining(TimePolicy.Extended))
        assertTrue(last.spend(Long.MAX_VALUE / 3, TimePolicy.Standard).spent)
    }

    private companion object {
        const val FUSE = 8_000L
    }
}
