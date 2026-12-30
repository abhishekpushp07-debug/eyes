package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.screen.*
import studio.engine.director.CallTiming
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector

internal class ConnectedCallTest {
    private val open = Open("one", "a", 4, Kind.Incoming)
    private val prompt = AwaitingHand(open, Hand.CallEnd, "e")
    private fun replay(event: Open = open) = CallSelector().apply {
        accept(event)
        accept(Answer(event.id))
    }
    private val selected = replay()
    private val sent = mutableListOf<Pair<String, String>>()
    private val control = EndControl(selected) { id, act -> sent.add(id to act) }

    @Test fun outgoingSurvivesMoveOnAndMissedNotificationUntilClear() {
        val event = open.copy(kind = Kind.Outgoing)
        val view = CallSelector().apply { accept(event) }
        fun display(timer: CallTiming?, surface: Surface = Surface.Screen) =
            view.outgoing(event, timer, "s1", "s2", surface)
        assertEquals("s1", display(null)?.status)
        val timer = CallTiming.ring(false)
        assertEquals("s2", display(timer)?.status)
        assertEquals(CallTiming.Result.MoveOn, timer.advance(6000))
        view.accept(Missed("two", "b", 7))
        assertFalse(assertNotNull(display(timer, Surface.Chip)).endEnabled)
        assertNull(display(timer, Surface.Locked))
        assertEquals("s2", display(timer)?.status)
        view.accept(Clear("one"))
        assertNull(display(timer))
    }

    @Test fun actualIncomingAnswerThenTwoRevealedRowsAndOneEnd() {
        val view = CallSelector().apply { accept(open) }
        val ring = IncomingCall { id, input ->
            assertEquals(Input.CallAnswer("p"), input)
            view.accept(Answer(id))
        }
        val answer = assertNotNull(ring.authorize(open, Offer.Performed("p")))
        assertNotNull(ring.attach(answer, view, 0)).press(Control.Answer, 17)
        val rows = listOf(Caption("one", "a", "x"), Caption("one", null, "y"))
        assertEquals("0:00", view.connected(open, emptyList())?.time)
        view.accept(Position("one", 999, "a"))
        assertEquals(rows.take(1), view.connected(open, rows.take(1))?.rows)
        view.accept(Position("one", 61000, null))
        val rendered = view.connected(open, rows + Caption("other", "b", "z"))
        assertEquals(ConnectedCall("a", "1:01", null, rows), rendered)
        selected.accept(Position("one", 61000, null))
        val end = assertNotNull(control.attach(control.authorize(prompt), view))
        repeat(2) { press(Button.End, end) { fail() } }
        assertEquals(listOf("one" to "e"), sent)
    }

    @Test fun terminalTickCannotLeaveAnEqualButIndependentWriterBehind() {
        val grant = assertNotNull(control.authorize(prompt))
        assertNull(control.attachWriter(grant, replay()))
        val live = assertNotNull(control.attachWriter(grant, selected))
        selected.accept(Position(open.id, 1000, null))
        repeat(2) { live.end() }
        assertEquals(listOf(open.id to prompt.act), sent)
    }

    @Test fun aSpeakerChangeAfterDrawingEndRequiresTheCurrentViewBeforeSubmission() {
        val drawn = replay()
        val grant = assertNotNull(control.authorize(prompt))
        val first = assertNotNull(control.attach(grant, drawn))
        assertTrue(first.enabled)
        selected.accept(Position(open.id, 0, "a"))
        press(Button.End, first) { fail() }
        assertFalse(first.enabled)
        assertTrue(sent.isEmpty())
        first.detach()
        assertNull(control.attach(grant, drawn))
        val current = assertNotNull(control.attachWriter(grant, selected))
        drawn.accept(Position(open.id, 0, "a"))
        press(Button.End, first) { fail() }
        assertTrue(sent.isEmpty())
        repeat(2) { press(Button.End, current) { fail() } }
        assertEquals(listOf(open.id to prompt.act), sent)
    }

    @Test fun furnitureShakesAndAnUnrelatedPromptCannotEnd() {
        assertNull(control.authorize(prompt.copy(hand = Hand.Other)))
        assertNull(control.authorize(prompt.copy(open = open.copy(time = 5))))
        press(Button.End, null) { fail() }
        val host = assertNotNull(control.attach(control.authorize(prompt), selected))
        val refused = mutableListOf<Button>()
        for (button in listOf(Button.Mute, Button.Keypad, Button.Speaker)) press(button, host, refused::add)
        assertEquals(listOf(Button.Mute, Button.Keypad, Button.Speaker), refused)
        assertTrue(host.enabled)
        assertTrue(sent.isEmpty())
    }

    @Test fun withdrawnOrDetachedControlAndSameContactReplacementCannotSpend() {
        val grant = assertNotNull(control.authorize(prompt))
        assertNull(control.attach(EndControl.Grant(prompt), replay()))
        assertNull(control.attach(null, replay()))
        assertNull(control.attach(grant, replay(open.copy(time = 5))))
        val first = assertNotNull(control.attach(grant, replay()))
        first.detach()
        val next = assertNotNull(control.attach(grant, replay()))
        first.end()
        selected.accept(Finish("one", 0))
        selected.accept(open.copy(id = "two"))
        selected.accept(Answer("two"))
        next.end()
        assertFalse(next.enabled)
        val second = assertNotNull(control.authorize(prompt.copy(open = open.copy(id = "two"))))
        val last = assertNotNull(control.attach(second, selected))
        control.withdraw(second)
        last.end()
        assertTrue(sent.isEmpty())
    }

    @Test fun twoRolledBackViewsAndAnUncertainCallbackCannotRepeatEnd() {
        lateinit var host: EndControl.Window
        val issuer = EndControl(selected) { id, act ->
            sent.add(id to act)
            host.end()
            error("uncertain")
        }
        val grant = assertNotNull(issuer.authorize(prompt))
        val copies = listOf(replay(), replay())
        host = assertNotNull(issuer.attach(grant, selected))
        assertNull(issuer.attach(grant, copies.first()))
        assertFailsWith<IllegalStateException> { host.end() }
        for (view in copies) {
            assertNull(issuer.attach(grant, view))
            assertNull(issuer.authorize(prompt))
        }
        assertEquals(listOf("one" to "e"), sent)
    }
}
