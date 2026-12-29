package studio.engine

import studio.engine.director.Countdown
import studio.engine.director.TimePolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class CountdownEdgesTest {
    @Test
    fun nothingAndLessThanNothingAreSpent() {
        for (written in longArrayOf(NOTHING, -SHORT, Long.MIN_VALUE)) {
            assertTrue(Countdown(written).spent, "$written")
            assertEquals(NOTHING, Countdown(written).remaining(TimePolicy.Extended))
        }
        // What a damaged save may hold.
        assertTrue(Countdown(SHORT, left = -SHORT).spent)
    }

    @Test
    fun aClockThatJumpsBackGivesNoTime() {
        assertEquals(Countdown(SHORT), Countdown(SHORT).spend(-SHORT, TimePolicy.Standard))
    }

    @Test
    fun aVeryLongWaitSpendsAndNeverRefills() {
        for (policy in listOf(TimePolicy.Standard, TimePolicy.Extended)) {
            assertTrue(Countdown(SHORT).spend(Long.MAX_VALUE, policy).spent, policy.name)
            assertTrue(Countdown(SHORT).spend(Long.MAX_VALUE / HALF, policy).spent, policy.name)
        }
    }

    @Test
    fun whatIsLeftNeverExceedsTheWholeUnderAnyPolicy() {
        for (policy in TimePolicy.entries) {
            val clock = Countdown(SHORT)
            assertEquals(clock.total(policy), clock.remaining(policy), policy.name)
        }
    }

    private companion object {
        const val NOTHING = 0L
        const val SHORT = 9L
        const val HALF = 2
    }
}
