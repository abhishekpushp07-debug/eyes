package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.screen.*
import studio.apps.calls.screen.Control.*
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector

internal class CallRepliesTest {
    private val open = Open("ring", "caller", 93, Kind.Incoming, staged = true)
    private val selected = CallSelector().apply { accept(open) }
    private val choice = Offer.Choice(null, "decline", "send")
    private val label = "  Synthetic · 7  "
    private val inputs = mutableListOf<Input>()
    private val thread = mutableListOf<Pair<String, String>>()
    private val audio = mutableListOf<RealInterruptions.Save?>()
    // Synthetic receiver owns delivery. The UI can only choose an option ID or time out.
    private val host = RealInterruptions(selected, audio::add) { id, input ->
        assertEquals(open.id, id)
        inputs.add(input)
        if (input == Input.Choose("send")) thread.add(open.contact to label)
        selected.accept(Resolve(id, if (input == Input.Timeout) Kind.Missed else Kind.Declined))
    }
    private fun bind() = assertNotNull(CallReplies.authorize(host, open, choice, label, "out", 18000))
    private fun visit(bound: CallReplies) = assertNotNull(bound.request(assertNotNull(host.save))).apply { gain() }

    @Test fun twoCancellationsAndOneExactLabelDeliverOnlyTheConfirmedOption() {
        val screen = visit(bind())
        repeat(2) {
            val old = assertNotNull(screen.press(1, Message))
            assertEquals(label, old.text)
            assertNull(screen.press(1, Decline))
            old.cancel()
            assertNull(old.text)
            old.choose(Long.MAX_VALUE)
        }
        assertTrue(inputs.isEmpty())
        assertEquals(4L, host.save?.activeMs)
        val sheet = assertNotNull(screen.press(0, Message))
        sheet.choose(-1)
        assertEquals(label, sheet.text)
        repeat(2) { sheet.choose(17995) }
        assertNull(sheet.text)
        assertEquals(listOf<Input>(Input.Choose("send")), inputs)
        assertEquals(listOf("caller" to label), thread)
        assertEquals(Kind.Declined, selected.callLog().entries.single().kind)
        assertNull(audio.last())
    }

    @Test fun untouchedRingFillsThreeDotsAndShowsMissedOnlyOnTheCommittedRow() {
        val bound = bind()
        val screen = visit(bound)
        val previous = selected.callLog()
        assertEquals(listOf(1, 1, 2, 2, 3, 3), listOf(0L, 5999, 1, 5999, 1, 5999).map(screen::sample))
        assertTrue(inputs.isEmpty())
        assertNull(screen.sample(1))
        assertNull(screen.sample(1))
        assertEquals(listOf<Input>(Input.Timeout), inputs)
        assertTrue(thread.isEmpty())
        assertNull(audio.last())
        assertNull(bound.missed(previous, "missed"))
        assertEquals("missed", bound.missed(selected.callLog(), "missed"))
    }

    @Test fun staleSheetCannotSpendTheLastMillisecondAndTimeoutWinsAnExactTie() {
        val bound = bind()
        val first = visit(bound)
        val stale = assertNotNull(first.press(17999, Message))
        first.loss()
        assertNull(stale.text)
        val saved = assertNotNull(host.save)
        assertNull(bound.request(saved.copy(activeMs = 0)))
        val resumed = visit(bound)
        val fresh = assertNotNull(resumed.press(0, Message))
        stale.choose(1)
        assertEquals(3, resumed.sample(0))
        assertTrue(inputs.isEmpty())
        fresh.choose(1)
        assertNull(fresh.text)
        assertEquals(listOf<Input>(Input.Timeout), inputs)
        repeat(2) { assertNull(bound.request(saved.copy())) }
    }

    @Test fun shortRingDotsAndConfirmationShareTheRemainingTimeAcrossFocusLoss() {
        val offer = choice.copy(durationMs = 6000)
        val bound = assertNotNull(CallReplies.authorize(host, open, offer, label, "out"))
        val first = visit(bound)
        assertEquals(listOf(1, 2, 2, 3), listOf(1999L, 1, 1999, 1).map(first::sample))
        val stale = assertNotNull(first.press(1999, Message))
        first.loss()
        val resumed = visit(bound)
        stale.choose(Long.MAX_VALUE)
        assertEquals(3, resumed.sample(0))
        assertTrue(inputs.isEmpty())
        assertNotNull(resumed.press(0, Message)).choose(1)
        assertEquals(listOf<Input>(Input.Timeout), inputs)
        assertTrue(thread.isEmpty())
    }

    @Test fun unboundOrAmbiguousReplyAndConflictingDurationStayClosed() {
        assertNull(CallReplies.authorize(host, open, choice.copy(message = null), label, "out", 18000))
        assertNull(CallReplies.authorize(host, open, choice, " ", "out", 18000))
        assertNull(CallReplies.authorize(host, open, choice, label, "send", 18000))
        assertNull(CallReplies.authorize(host, open, choice, label, "out", 6000))
        assertNull(host.save)
        assertTrue(inputs.isEmpty())
        visit(bind()).press(0, Decline)
        assertEquals(listOf<Input>(Input.Choose("decline")), inputs)
        assertTrue(thread.isEmpty())
    }

    @Test fun abandonedBindingCannotRestoreEvenWithAMatchingCheckpoint() {
        val bound = bind()
        val screen = visit(bound)
        val sheet = assertNotNull(screen.press(17999, Message))
        val saved = assertNotNull(host.save)
        bound.withdraw()
        assertNull(sheet.text)
        sheet.choose(1)
        repeat(2) { assertNull(bound.request(saved.copy())) }
        assertNull(CallReplies.authorize(host, open, choice, label, "out", 18000))
        assertTrue(inputs.isEmpty())
        assertNull(audio.last())
    }

    @Test fun losingSelectionClosesTheSheetWithoutSendingOrClaimingAMiss() {
        val bound = bind()
        val screen = visit(bound)
        val sheet = assertNotNull(screen.press(0, Message))
        selected.accept(Resolve(open.id, Kind.Declined))
        assertNull(screen.sample(0))
        assertNull(sheet.text)
        sheet.choose(18000)
        assertTrue(inputs.isEmpty())
        assertNull(bound.missed(selected.callLog(), "missed"))
    }
}
