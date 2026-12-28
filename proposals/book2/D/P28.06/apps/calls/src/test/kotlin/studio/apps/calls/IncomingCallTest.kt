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

    @Test fun slideUpPerformsExactlyOneActAndAllOtherControlsAreInert() {
        val event = ring.copy(staged = false)
        val grant = assertNotNull(issuer.authorize(event, Offer.Performed("p")))
        val host = assertNotNull(issuer.attach(grant, replay(event), 0))
        assertEquals(listOf(Answer), Control.entries.filter(host::enabled))
        host.press(Decline, 1)
        host.press(Message, 2)
        assertTrue(sent.isEmpty())
        repeat(3) { host.press(Answer, 17999) }
        host.sample(18000)
        assertEquals(listOf<Pair<String, Input>>("r" to Input.CallAnswer("p")), sent)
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
}
