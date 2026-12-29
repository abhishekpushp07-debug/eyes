package studio.apps.chat

import kotlin.test.*
import studio.apps.chat.live.CallEntry
import studio.apps.chat.live.CallEntry.Chat
import studio.apps.chat.live.CallEntry.Request
import studio.apps.chat.live.CallEntry.Thread
import studio.apps.chat.live.CallEntry.Waiting
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector

class CallEntryTest {
    private val peer = Chat("a", Thread.Direct, true)
    private val start = Waiting.Start("act-1", "a")
    private val selected = CallSelector()
    private val restored = CallSelector()
    private val sent = mutableListOf<Request>()
    private val host = CallEntry(selected, { kind, count -> "$kind/$count" }, sent::add)

    @Test fun otherContactUsesViewOnlyThenMatchingContactPerformsOnce() {
        val other = assertNotNull(host.select("v1", peer.copy(contact = "b"), start, restored))
        other.press()
        other.press()
        val same = assertNotNull(host.select("v2", peer, start, restored))
        same.press()
        same.press()
        assertEquals(listOf(Request.Unwritten("b"), Request.CallStart(start)), sent)
        assertTrue(selected.callLog().entries.isEmpty())
    }

    @Test fun pillRequiresExactRevealedOccurrenceAndSharesDescription() {
        for (copy in listOf(selected, restored)) {
            copy.accept(Missed("first", "a", 4, 3))
            copy.accept(Missed("other", "b", 4, 3))
            copy.accept(Missed("second", "a", 4, 3))
        }
        val (first, other) = restored.callLog().entries
        val frame = assertNotNull(host.select("v", peer.copy(callable = false), Waiting.None, restored))
        assertFalse(frame.hasButton)
        assertEquals("Missed/3", frame.pill(first))
        frame.open(first.copy(count = 2))
        frame.open(other)
        frame.open(first)
        frame.open(first)
        assertEquals(Request.Log(first), sent.single())
    }

    @Test fun ineligibleOrUnknownSelectionNeverDials() {
        for (kind in listOf(Thread.Group, Thread.Service)) {
            val frame = assertNotNull(host.select(kind.name, peer.copy(kind = kind), start, restored))
            assertFalse(frame.hasButton)
            frame.press()
        }
        val old = assertNotNull(host.select("v", peer, start, restored))
        assertNull(host.select("unknown", peer, null, restored))
        old.press()
        assertTrue(sent.isEmpty())
    }

    @Test fun changedRowsOrRecordingBlockTheOldButton() {
        val frame = assertNotNull(host.select("a", peer, start, restored))
        selected.accept(Recording("rec", true))
        frame.press()
        selected.accept(Recording("rec", false))
        restored.accept(Missed("x", "a", 2))
        frame.press()
        assertNull(host.select("b", peer, start, restored))
        assertTrue(sent.isEmpty())
    }

    @Test fun previouslyRevealedOccurrenceCannotBePerformedAgain() {
        for (copy in listOf(selected, restored)) copy.accept(Missed(start.occurrence, start.contact, 4))
        assertNull(host.select("v", peer, start, restored))
        assertTrue(sent.isEmpty())
    }

    @Test fun uncertainDispatchSpendsOccurrenceBeforeReentryAndRollback() {
        lateinit var frame: CallEntry.Frame
        val owner = CallEntry(selected, { _, _ -> "" }) {
            sent.add(it)
            frame.press()
            error("lost response")
        }
        frame = assertNotNull(owner.select("first", peer, start, restored))
        assertFailsWith<IllegalStateException> { frame.press() }
        assertNull(owner.select("new", peer, start.copy(), CallSelector()))
        assertNull(owner.select("first", peer, Waiting.None, CallSelector()))
        assertEquals(Request.CallStart(start), sent.single())
    }
}
