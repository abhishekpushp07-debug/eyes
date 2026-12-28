package studio.engine

import kotlin.test.*
import studio.engine.director.CallTiming
import studio.engine.director.CallTiming.Result.*
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector
import studio.engine.session.CallState.*

internal class CallTimingTest {
    @Test fun moveOnAndTimeoutEachUseTheWholeBudgetEvenUnderHurry() {
        for (wait in listOf(false, true)) {
            val budget = if (wait) 18000L else 6000L
            val ring = CallTiming.ring(wait)
            assertEquals(budget, ring.animationMs)
            assertNull(ring.advance(1))
            assertNull(ring.hurry())
            assertNull(ring.advance(budget - 2))
            assertNull(ring.hurry())
            assertEquals(1L, ring.remainingMs)
            assertEquals(if (wait) Timeout else MoveOn, ring.advance(1))
            assertNull(ring.advance(Long.MAX_VALUE))
        }
    }

    @Test fun lengthOnlyRevealIsDelayedUntilEndAndKeepsWrittenSecondsWhenHurried() {
        for (skip in listOf(false, true)) {
            val call = CallSelector()
            val timer = CallTiming.lapse(400)
            val reveal = LengthOnly("l", "a", 12, assertNotNull(timer.writtenDurationSec))
            assertEquals(4000L, timer.animationMs)
            assertNull(timer.advance(if (skip) 0 else 3999))
            assertTrue(call.callLog().entries.isEmpty())
            assertEquals(End, if (skip) timer.hurry() else timer.advance(1))
            call.accept(reveal)
            assertEquals(Ended("a", 400, null), call.call)
            assertEquals(Kind.LengthOnly, call.callLog().entries.single().kind)
            assertNull(timer.hurry())
            assertNull(timer.advance(1))
        }
    }

    @Test fun profileAndClockBoundariesDoNotWrap() {
        for (duration in listOf(2000L, 8000L))
            assertEquals(End, CallTiming.lapse(0, duration).advance(Long.MAX_VALUE))
        for (duration in listOf(1999L, 8001L))
            assertFailsWith<IllegalArgumentException> { CallTiming.lapse(0, duration) }
        val ring = CallTiming.ring(true, 3)
        assertFailsWith<IllegalArgumentException> { ring.advance(-1) }
        assertEquals(9000L, ring.remainingMs)
        assertEquals(Timeout, ring.advance(Long.MAX_VALUE))
    }
}
