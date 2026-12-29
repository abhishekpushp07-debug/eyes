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
        assertEquals(LONG_FUSE, clock.total(TimePolicy.Extended))
        assertTrue(clock.spend(FUSE, TimePolicy.Standard).spent)
        assertFalse(clock.spend(LONG_FUSE - A_THIRD, TimePolicy.Extended).spent)
        assertTrue(clock.spend(LONG_FUSE, TimePolicy.Extended).spent)
        assertEquals(clock, clock.spend(Long.MAX_VALUE, TimePolicy.Untimed))
    }

    @Test
    fun aChangeOfPolicyInTheMiddleLosesNothing() {
        var clock = Countdown(FUSE)
        repeat(FUSE.toInt()) { ms ->
            assertFalse(clock.spent)
            // One long millisecond, then two short ones: a third and two thirds of the written one.
            clock = clock.spend(A_THIRD, TimePolicy.Extended).spend(TWO_THIRDS, TimePolicy.Extended)
            assertEquals(FUSE - ms - SHORTEST, clock.remaining(TimePolicy.Standard))
        }
        assertTrue(clock.spent)
    }

    @Test
    fun aClockThatStillHasAThirdOfAMillisecondShowsTime() {
        val last = Countdown(SHORTEST).spend(TWO_THIRDS, TimePolicy.Extended)
        assertEquals(SHORTEST, last.remaining(TimePolicy.Standard))
        assertEquals(SHORTEST, last.remaining(TimePolicy.Extended))
        assertTrue(last.spend(FUSE, TimePolicy.Standard).spent)
    }

    private companion object {
        const val FUSE = 8_000L
        const val LONG_FUSE = 24_000L
        const val SHORTEST = 1L

        // While time is extended a real millisecond spends a third of a written one.
        const val A_THIRD = 1L
        const val TWO_THIRDS = 2L
    }
}
