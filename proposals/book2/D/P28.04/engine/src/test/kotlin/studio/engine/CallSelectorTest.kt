package studio.engine

import kotlin.test.*
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector
import studio.engine.session.CallState.*

internal class CallSelectorTest {
    private val selector = CallSelector()
    private val ring = Open("r", "a", 2, Kind.Incoming, staged = true)

    @Test fun dialingSurvivesUnrelatedRevealsUntilTheBoundaryThenFourRowsStayInRevealOrder() {
        selector.accept(Missed("m1", "a", 8, 3))
        selector.accept(Missed("m2", "a", 8))
        val dial = Open("d", "b", 9, Kind.Outgoing)
        selector.accept(dial)
        val before = selector.callLog()
        for (reveal in listOf(dial, Clear("old"), Answer("old"), Finish("old", 1))) {
            selector.accept(reveal)
            assertEquals(Dialing("b"), selector.call)
        }
        selector.accept(Clear("d"))
        selector.accept(LengthOnly("l", "b", 2, 400))
        assertEquals(Ended("b", 400, null), selector.call)
        val log = selector.callLog()
        assertEquals(listOf("m1", "m2", "d", "l"), log.entries.map { it.id })
        assertEquals(400, log.entries.last().durationSec)
        assertEquals(2L, log.entries.last().storyMs)
        assertEquals(4L, log.missedCount)
        assertEquals(3, before.entries.size)
        assertFailsWith<UnsupportedOperationException> { (log.entries as MutableList).clear() }
    }

    @Test fun recordingKeepsOwnershipAndRejectsTheSameAttemptOnlyOnce() {
        selector.accept(Recording("mic", true))
        repeat(2) { selector.accept(ring) }
        assertEquals(listOf("r"), selector.faults)
        assertEquals("mic", selector.recording)
        selector.accept(Recording("mic", false))
        selector.accept(ring)
        assertEquals(Idle, selector.call)
        assertTrue(selector.callLog().entries.isEmpty())
    }

    @Test fun sameContactDoesNotAuthorizeAnEarlierAnswerOrASecondOwner() {
        selector.accept(ring)
        selector.accept(Recording("mic", true))
        selector.accept(ring.copy(id = "other"))
        assertNull(selector.recording)
        assertEquals(listOf("mic", "other"), selector.faults)
        selector.accept(Resolve("r", Kind.Missed))
        selector.accept(ring.copy(id = "next"))
        selector.accept(Answer("r"))
        assertEquals("next", selector.ringingId)
        assertEquals(Ringing("a"), selector.call)
        selector.accept(Answer("next"))
        selector.accept(Position("next", 20, "a"))
        selector.accept(Position("next", 10, null))
        assertEquals(Connected("a", 20, "a"), selector.call)
        assertNull(selector.ringingId)
        selector.accept(Finish("next", 1))
        val rows = selector.callLog().entries
        assertTrue(rows.all { it.staged })
        assertEquals(listOf(Kind.Missed, Kind.Incoming), rows.map { it.kind })
        assertEquals(1, rows.last().durationSec)
    }
}
