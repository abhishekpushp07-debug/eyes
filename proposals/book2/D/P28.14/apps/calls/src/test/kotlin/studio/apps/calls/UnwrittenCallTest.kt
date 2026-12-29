package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.log.CallLogScreen
import studio.apps.calls.screen.*
import studio.apps.calls.screen.UnwrittenCall.Interaction
import studio.apps.calls.screen.UnwrittenCall.Result.*
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector
import studio.engine.session.CallState

internal class UnwrittenCallTest {
    private val selected = CallSelector()
    private val free = Interaction(false, null)
    private fun episode() = UnwrittenCall(selected, 3, "tone", "absent").apply { refresh(free) }
    private val calls = episode()

    @Test fun contactPageRequestOnlyChangesViewState() {
        val journal = listOf(Missed("m", "x", 5, 3))
        journal.forEach(selected::accept)
        val before = selected.callLog().entries
        val log = CallLogScreen(selected, CallLogScreen.App("label", "icon"), { 1 }, { "name" }) { _, _ -> "row" }
        val visit = assertNotNull(log.authorize("visit"))
        val frame = assertNotNull(log.attach(visit, selected))
        val page = assertNotNull(frame.openContact("m"))
        repeat(2) { page.call { assertEquals(Started, calls.press(it, 6)) } }
        val ring = assertNotNull(calls.frame)
        assertEquals(OutgoingCall("x", "tone", Surface.Screen), ring.screen)
        assertFalse(ring.screen.endEnabled)
        assertEquals(9000L, ring.ringbackMs)
        calls.messageShown(ring)
        calls.elapsed(ring, 8999)
        assertSame(ring, calls.frame)
        calls.elapsed(ring, 9000)
        val answer = assertNotNull(calls.frame)
        assertNull(answer.ringbackMs)
        assertEquals("absent", answer.screen.status)
        calls.messageShown(answer)
        assertNull(calls.frame)
        assertEquals(UnwrittenCall.Row("x", 6), calls.log.single())
        assertTrue(calls.log.single().muted)
        assertEquals(before, selected.callLog().entries)
        assertEquals(CallState.Idle, selected.call)
        assertTrue(selected.faults.isEmpty())
        assertEquals(1, frame.badge)
    }

    @Test fun fourthAndLaterSkipRingForOneContactInOneEpisode() {
        repeat(5) {
            assertEquals(Started, calls.press("x", 1))
            val screen = assertNotNull(calls.frame)
            if (it < 3) {
                assertEquals(9000L, screen.ringbackMs)
                calls.elapsed(screen, Long.MAX_VALUE)
            } else assertNull(screen.ringbackMs)
            val result = assertNotNull(calls.frame)
            assertEquals("absent", result.screen.status)
            calls.messageShown(result)
        }
        assertEquals(Started, calls.press("y", 2))
        assertEquals(9000L, calls.frame?.ringbackMs)
        assertEquals(listOf("y") + List(5) { "x" }, calls.log.map { it.contact })
        calls.retire()
        calls.refresh(free)
        assertNull(calls.frame)
        assertTrue(calls.log.isEmpty())
        assertEquals(Hold, calls.press("x", 3))
        val next = episode()
        assertEquals(Started, next.press("x", 4))
        assertEquals(9000L, next.frame?.ringbackMs)
    }

    @Test fun refusedAndWrittenRequestsNeverSpendAttempts() {
        calls.refresh(null)
        assertEquals(Hold, calls.press("x", 1))
        calls.refresh(Interaction(false, "x"))
        assertEquals(Hold, calls.press("x", 1))
        calls.refresh(Interaction(true, null))
        assertEquals(Shake, calls.press("x", 1))
        calls.refresh(free)
        selected.accept(Recording("r", true))
        assertEquals(Shake, calls.press("x", 1))
        selected.accept(Recording("r", false))
        selected.accept(Open("c", "y", 1, Kind.Outgoing))
        assertEquals(Shake, calls.press("x", 1))
        selected.accept(Clear("c"))
        assertTrue(calls.log.isEmpty())
        calls.refresh(Interaction(false, "y"))
        assertEquals(Started, calls.press("x", 2))
        assertEquals(Shake, calls.press("y", 3))
        assertEquals(1, calls.log.size)
    }

    @Test fun staleOrCopiedCallbacksCannotShortenANewerRingOrDismissItsMessage() {
        calls.press("x", 1)
        val first = assertNotNull(calls.frame)
        calls.elapsed(UnwrittenCall.Frame(first.screen, first.ringbackMs), 9000)
        assertSame(first, calls.frame)
        calls.elapsed(first, 9000)
        val message = assertNotNull(calls.frame)
        assertEquals(Shake, calls.press("x", 2))
        calls.messageShown(message)
        calls.press("x", 3)
        val next = assertNotNull(calls.frame)
        calls.elapsed(first, 9000)
        assertSame(next, calls.frame)
        calls.elapsed(next, 9000)
        calls.messageShown(message)
        assertEquals("absent", calls.frame?.screen?.status)
    }

    @Test fun storyPreemptionSilencesTheLoopAndWithdrawalCannotResumeIt() {
        calls.press("x", 1)
        val first = assertNotNull(calls.frame)
        selected.accept(Open("in", "y", 2, Kind.Incoming))
        calls.refresh(free)
        selected.accept(Resolve("in", Kind.Declined))
        selected.accept(Clear("in"))
        calls.elapsed(first, 9000)
        assertNull(calls.frame)
        calls.press("x", 3)
        calls.refresh(Interaction(true, null))
        calls.refresh(free)
        assertNull(calls.frame)
        assertEquals(2, calls.log.size)
        assertEquals(Kind.Declined, selected.callLog().entries.single().kind)
    }

    @Test fun missingLabelsOrOutOfProfileTimingHoldWithoutCharging() {
        for (host in listOf(UnwrittenCall(selected, 1, "a", "b"), UnwrittenCall(selected, 7, "a", "b"),
            UnwrittenCall(selected, 2, "a", " "), UnwrittenCall(selected, 2, "", "b"))) {
            host.refresh(free)
            assertEquals(Hold, host.press("x", 1))
            assertTrue(host.log.isEmpty())
        }
    }
}
