package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.screen.*
import studio.apps.calls.screen.Control.*
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector

internal class IncomingCallTest {
    private val ring = Open("r", "a", 1, Kind.Incoming, staged = true)
    private val choice = Offer.Choice("a1", "d1", "m1")
    private val sent = mutableListOf<Pair<String, Input>>()
    private val issuer = IncomingCall { id, input -> sent.add(id to input) }
    private fun replay(open: Open = ring) = CallSelector().apply { accept(open) }

    @Test fun rejectUnsupportedWaitsBeforeIssuingAndKeepOneActiveBudgetAcrossDetach() {
        for (ms in listOf(Long.MIN_VALUE, -1L, 0L, 3000L, 6001L, 21000L, Long.MAX_VALUE)) {
            assertNull(issuer.authorize(ring, choice.copy(durationMs = ms)))
        }
        val grant = assertNotNull(issuer.authorize(ring, choice.copy(durationMs = 9000)))
        val first = assertNotNull(issuer.attach(grant, replay(), 100))
        first.detach(9099)
        val last = assertNotNull(issuer.attach(grant, replay(), 30000))
        first.press(Answer, Long.MAX_VALUE)
        assertTrue(last.sample(30000))
        last.press(Decline, 30001)
        assertEquals(listOf<Pair<String, Input>>("r" to Input.Timeout), sent)
    }

    @Test fun slideUpPerformsExactlyOneActAndAllOtherControlsAreInert() {
        val event = ring.copy(staged = false)
        val grant = assertNotNull(issuer.authorize(event, Offer.Performed("p")))
        val host = assertNotNull(issuer.attach(grant, replay(event), 0))
        assertEquals(listOf(Answer), Control.entries.filter(host::enabled))
        host.press(Decline, 1)
        host.press(Message, 2)
        assertTrue(sent.isEmpty())
        val up = IncomingSlide(host, Answer, 8f)
        repeat(3) { up.finish(0f, -8f, 17999) }
        host.sample(18000)
        assertEquals(listOf<Pair<String, Input>>("r" to Input.CallAnswer("p")), sent)
    }

    @Test fun aCompletedSlideNeedsFiniteVerticalTravelInTheOfferedDirection() {
        val grant = assertNotNull(issuer.authorize(ring, choice))
        val host = assertNotNull(issuer.attach(grant, replay(), 0))
        for (threshold in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            IncomingSlide(host, Decline, threshold).finish(0f, 10f, 1)
        }
        for ((x, y) in listOf(0f to 7f, 8f to 8f, -10f to 9f, 0f to -10f, Float.NaN to 9f, 0f to Float.POSITIVE_INFINITY)) {
            val down = IncomingSlide(host, Decline, 8f)
            down.finish(x, y, 2)
            down.finish(0f, 10f, 3)
        }
        IncomingSlide(host, Answer, 8f).finish(0f, 10f, 4)
        IncomingSlide(host, Message, 8f).finish(0f, 10f, 5)
        assertTrue(sent.isEmpty())
        IncomingSlide(host, Decline, 8f).finish(-7f, 8f, 6)
        assertEquals("r" to Input.Choose("d1"), sent.single())
    }

    @Test fun absentRolesAndRetiredWindowsCannotAnswerAndTimeoutWinsAtRelease() {
        val grant = assertNotNull(issuer.authorize(ring, choice.copy(decline = null)))
        val host = assertNotNull(issuer.attach(grant, replay(), 0))
        IncomingSlide(host, Decline, 8f).finish(0f, 12f, 1)
        val stale = IncomingSlide(host, Answer, 8f)
        host.detach(2)
        val current = assertNotNull(issuer.attach(grant, replay(), 2))
        stale.finish(0f, -12f, 18000)
        assertTrue(sent.isEmpty())
        IncomingSlide(current, Answer, 8f).finish(0f, -8f, 18000)
        assertEquals("r" to Input.Timeout, sent.single())
    }

    @Test fun upwardChoiceUsesItsBoundAnswerOnce() {
        val grant = assertNotNull(issuer.authorize(ring, choice))
        val host = assertNotNull(issuer.attach(grant, replay(), 0))
        val up = IncomingSlide(host, Answer, 8f)
        repeat(2) { up.finish(-2f, -9f, 1) }
        assertEquals("r" to Input.Choose("a1"), sent.single())
    }

    @Test fun everyOfferedRoleUsesItsOwnOptionAndAbsentRolesStayInert() {
        for ((role, option) in listOf(Answer to "a1", Decline to "d1", Message to "m1")) {
            val event = ring.copy(id = option)
            val grant = assertNotNull(issuer.authorize(event, choice))
            val host = assertNotNull(issuer.attach(grant, replay(event), 0))
            assertTrue(Control.entries.all(host::enabled))
            host.press(role, 1)
            host.press(Answer, 2)
            assertEquals(option to Input.Choose(option), sent.last())
        }
        val grant = assertNotNull(issuer.authorize(ring, choice.copy(answer = null, decline = null)))
        val host = assertNotNull(issuer.attach(grant, replay(), 0))
        assertEquals(listOf(Message), Control.entries.filter(host::enabled))
        host.press(Answer, 1)
        host.press(Decline, 2)
        assertEquals(3, sent.size)
    }

    @Test fun staleWindowsCannotSpendTheLastMillisecondAndAnExactTieTimesOut() {
        val grant = assertNotNull(issuer.authorize(ring, choice))
        val old = assertNotNull(issuer.attach(grant, replay(), 0))
        assertNull(issuer.attach(grant, replay(), 1))
        old.detach(17999)
        val fresh = assertNotNull(issuer.attach(grant, replay(), 90000))
        old.press(Answer, 18000)
        fresh.press(Answer, 89999)
        assertTrue(sent.isEmpty())
        fresh.press(Answer, 90001)
        old.detach(Long.MAX_VALUE)
        assertEquals(listOf<Pair<String, Input>>("r" to Input.Timeout), sent)
    }

    @Test fun performedFallbackDoesNotSendAChoiceOrASecondAct() {
        val event = ring.copy(staged = false)
        val grant = assertNotNull(issuer.authorize(event, Offer.Performed("p")))
        val host = assertNotNull(issuer.attach(grant, replay(event), 1))
        host.sample(Long.MAX_VALUE)
        host.press(Answer, Long.MAX_VALUE)
        assertEquals(listOf<Pair<String, Input>>("r" to Input.PerformFallback), sent)
    }

    @Test fun twoRolledBackCopiesAndNoLocalSpentBitCannotReissueAfterSubmission() {
        val grant = assertNotNull(issuer.authorize(ring, choice))
        val saved = listOf(replay(), replay())
        assertNotNull(issuer.attach(grant, replay(), 0)).press(Answer, 1)
        for (projection in saved) {
            assertNull(issuer.attach(grant, projection, 0))
            assertNull(issuer.attach(null, projection, 0))
            assertNull(IncomingCall { _, _ -> fail() }.attach(grant, projection, 0))
            assertNull(issuer.authorize(ring, choice))
        }
        assertEquals(listOf<Pair<String, Input>>("r" to Input.Choose("a1")), sent)
    }

    @Test fun wrongOrWithdrawnGrantCannotSpendARestoredRing() {
        val grant = assertNotNull(issuer.authorize(ring, choice))
        assertNull(issuer.attach(IncomingCall.Grant(ring, choice), replay(), 0))
        assertNull(issuer.attach(grant, replay(ring.copy(contact = "b")), 0))
        assertNull(issuer.attach(grant, replay(ring.copy(time = 2)), 0))
        val host = assertNotNull(issuer.attach(grant, replay(), 0))
        issuer.withdraw(grant)
        host.press(Answer, 1)
        assertNull(issuer.attach(grant, replay(), 0))
        assertNull(issuer.authorize(ring, choice))
        assertTrue(sent.isEmpty())
    }

    @Test fun losingSelectionRetiresTheOldGrantWithoutBlockingAnotherCall() {
        assertNull(issuer.authorize(ring, choice.copy(answer = "d1")))
        val grant = assertNotNull(issuer.authorize(ring, choice))
        val state = replay()
        val old = assertNotNull(issuer.attach(grant, state, 0))
        state.accept(Resolve("r", Kind.Missed))
        old.detach(1)
        assertNull(issuer.attach(grant, replay(), 1))
        val second = ring.copy(id = "new")
        val next = assertNotNull(issuer.authorize(second, choice))
        val fresh = assertNotNull(issuer.attach(next, replay(second), 2))
        old.detach(3)
        fresh.press(Decline, 4)
        assertEquals(listOf<Pair<String, Input>>("new" to Input.Choose("d1")), sent)
    }

    @Test fun failedAcknowledgementAndNestedTapDoNotRearmTheOriginalGrant() {
        lateinit var host: IncomingCall.Window
        val receiver = IncomingCall { id, input ->
            sent.add(id to input)
            host.press(Decline, 3)
            error("lost acknowledgement")
        }
        val grant = assertNotNull(receiver.authorize(ring, choice))
        host = assertNotNull(receiver.attach(grant, replay(), 0))
        assertFailsWith<IllegalStateException> { host.press(Answer, 2) }
        assertNull(receiver.attach(grant, replay(), 0))
        assertNull(receiver.authorize(ring, choice))
        assertEquals(listOf<Pair<String, Input>>("r" to Input.Choose("a1")), sent)
    }

    @Test fun twoCancellationsLeaveTheRingLiveAndOnlyTheExactSheetCanConfirm() {
        val grant = assertNotNull(issuer.authorize(ring, choice))
        val host = assertNotNull(issuer.attach(grant, replay(), 0))
        repeat(2) {
            val dismissed = assertNotNull(host.openReply(1))
            assertFalse(Control.entries.any(host::enabled))
            assertNull(host.openReply(1))
            host.press(Decline, 1)
            dismissed.cancel()
            dismissed.confirm(Long.MAX_VALUE)
            host.press(Message, 1)
            assertTrue(host.enabled(Message))
        }
        val reply = assertNotNull(host.openReply(2))
        assertEquals("m1", reply.option)
        host.Reply(reply.option).confirm(Long.MAX_VALUE)
        reply.confirm(1)
        assertTrue(sent.isEmpty())
        repeat(2) { reply.confirm(17999) }
        assertEquals(listOf<Pair<String, Input>>("r" to Input.Choose("m1")), sent)
    }

    @Test fun detachRetiresTheSheetButKeepsTheDeadlineAndTimeoutWinsTheTie() {
        val grant = assertNotNull(issuer.authorize(ring, choice))
        val old = assertNotNull(issuer.attach(grant, replay(), 0))
        val stale = assertNotNull(old.openReply(17999))
        old.detach(17998)
        val fresh = assertNotNull(issuer.attach(grant, replay(), 60000))
        stale.confirm(Long.MAX_VALUE)
        fresh.press(Message, 60000)
        val reply = assertNotNull(fresh.openReply(60000))
        stale.cancel()
        assertTrue(sent.isEmpty())
        reply.confirm(60001)
        reply.confirm(Long.MAX_VALUE)
        assertEquals(listOf<Pair<String, Input>>("r" to Input.Timeout), sent)
    }

    @Test fun missingRoleAndLostSelectionNeverChooseAReply() {
        val grant = assertNotNull(issuer.authorize(ring, choice.copy(message = null)))
        val host = assertNotNull(issuer.attach(grant, replay(), 0))
        assertNull(host.openReply(1))
        issuer.withdraw(grant)
        val next = ring.copy(id = "next")
        val state = replay(next)
        val window = assertNotNull(issuer.attach(issuer.authorize(next, choice), state, 0))
        val reply = assertNotNull(window.openReply(1))
        state.accept(Resolve("next", Kind.Missed))
        reply.confirm(2)
        assertNull(window.openReply(3))
        assertTrue(sent.isEmpty())
    }

    @Test fun lostReplyAcknowledgementAndReentryNeverRepeatTheChoice() {
        lateinit var reply: IncomingCall.Window.Reply
        val host = IncomingCall { id, input ->
            sent.add(id to input)
            reply.confirm(3)
            error("unknown receipt")
        }
        val grant = assertNotNull(host.authorize(ring, choice))
        val window = assertNotNull(host.attach(grant, replay(), 0))
        reply = assertNotNull(window.openReply(1))
        assertFailsWith<IllegalStateException> { reply.confirm(2) }
        reply.confirm(4)
        assertNull(host.attach(grant, replay(), 5))
        assertEquals(listOf<Pair<String, Input>>("r" to Input.Choose("m1")), sent)
    }
}
