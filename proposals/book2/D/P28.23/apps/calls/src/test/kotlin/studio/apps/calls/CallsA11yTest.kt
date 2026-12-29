package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.CallsA11y.*
import studio.apps.calls.screen.*
import studio.apps.calls.screen.Control.*
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallFact.Answer as Answered
import studio.engine.session.CallSelector
import studio.engine.session.CallState

internal class CallsA11yTest {
    private val open = Open("r", "c", 5, Kind.Incoming)
    private val staged = open.copy(staged = true)
    private val selected = CallSelector()
    private val inputs = mutableListOf<Input>()
    private val heard = mutableListOf<Announcement>()
    private val host = RealInterruptions(selected, { true }) { id, input ->
        inputs.add(input)
        selected.accept(when (input) {
            is Input.CallAnswer, Input.Choose("a") -> Answered(id)
            Input.Timeout -> Resolve(id, Kind.Missed)
            else -> Resolve(id, Kind.Declined)
        })
    }
    private var ends = 0
    private val end = EndControl(selected) { id, act ->
        assertEquals("e", act)
        ends++
        selected.accept(Finish(id, 3))
    }
    private val reader = CallsA11y(host, end, heard::add)
    private val choice = Offer.Choice("a", "d", "m")

    private fun gain(grant: RealInterruptions.Grant) =
        assertNotNull(host.request(grant, assertNotNull(host.save))).apply { gain() }

    private fun replies(offer: Offer.Choice = choice): CallReplies {
        selected.accept(staged)
        return assertNotNull(CallReplies.authorize(host, staged, offer, "  R  ", "t"))
    }

    private fun visit(bound: CallReplies) = assertNotNull(bound.request(assertNotNull(host.save))).apply { gain() }

    @Test fun answerTwoFinishedLinesAndEndThroughSemanticsOnly() {
        selected.accept(open)
        val ring = assertNotNull(host.authorize(open, Offer.Performed("p")))
        val node = assertNotNull(reader.incoming("Caller", ring, gain(ring)))
        assertEquals(listOf(Answer), node.actions)
        node.perform(Decline, 0)
        assertTrue(inputs.isEmpty())
        repeat(2) { node.perform(Answer, 1) }
        assertEquals(listOf<Input>(Input.CallAnswer("p")), inputs)
        val connected = assertNotNull(host.authorize(open))
        var focus = gain(connected)
        val row = Caption(open.id, "c", "x")
        for (id in listOf("one", "two")) {
            val previous = focus
            assertTrue(host.reveal(connected, assertNotNull(host.save), id, "c"))
            reader.caption(previous, id, row)
            assertFalse(previous.playing)
            focus = gain(connected)
            reader.caption(focus, id, row.copy(occurrence = "other"))
            reader.caption(focus, id, row.copy(speaker = "other"))
            reader.caption(focus, id, row.copy(words = "   "))
            reader.caption(focus, "future", row)
            reader.caption(focus, id, row)
            focus.loss()
            focus = gain(connected)
            reader.caption(focus, id, row)
        }
        assertEquals(listOf<Announcement>(
            Incoming("Caller", listOf(Answer)), PoliteLine("c", "x"), PoliteLine("c", "x")
        ), heard)
        val waiting = end.authorize(AwaitingHand(open, Hand.CallEnd, "e"))
        val window = assertNotNull(reader.attachEnd(focus, waiting, selected))
        val stale = assertNotNull(reader.endAction(focus, window))
        focus.loss()
        stale()
        assertEquals(0, ends)
        val action = assertNotNull(reader.endAction(gain(connected), window))
        repeat(2) { action() }
        assertEquals(1, ends)
        assertIs<CallState.Ended>(selected.call)
    }

    @Test fun aMatchingCallOnAnotherWriterCannotSupplyTheEndAction() {
        fun CallsA11yTest.connect(): RealInterruptions.Focus {
            selected.accept(open)
            selected.accept(Answered(open.id))
            return gain(assertNotNull(host.authorize(open)))
        }
        val focus = connect()
        val other = CallsA11yTest()
        val elsewhere = other.connect()
        val prompt = AwaitingHand(open, Hand.CallEnd, "e")
        val grant = assertNotNull(end.authorize(prompt))
        val foreign = assertNotNull(other.end.authorize(prompt))
        assertNull(reader.attachEnd(focus, foreign, selected))
        assertNull(reader.attachEnd(elsewhere, grant, selected))
        val window = assertNotNull(reader.attachEnd(focus, grant, selected))
        val foreignWindow = assertNotNull(other.reader.attachEnd(elsewhere, foreign, other.selected))
        assertNull(reader.endAction(focus, foreignWindow))
        assertNull(reader.endAction(elsewhere, window))
        val action = assertNotNull(reader.endAction(focus, window))
        window.detach()
        action()
        assertEquals(0, ends + other.ends)
        val next = assertNotNull(reader.attachEnd(focus, grant, selected))
        action()
        assertEquals(0, ends + other.ends)
        assertNotNull(reader.endAction(focus, next)).invoke()
        assertEquals(1, ends)
        assertEquals(0, other.ends)
    }

    @Test fun allChoiceActionsUseOneNodeAndOnlyConfirmationSendsTheExactReply() {
        for ((action, option) in listOf(Answer to "a", Decline to "d", Message to "m")) {
            with(CallsA11yTest()) {
                val node = assertNotNull(reader.incoming("C", choice, visit(replies())))
                assertEquals(Control.entries.toList(), node.actions)
                assertEquals(listOf<Announcement>(Incoming("C", node.actions)), heard)
                val sheet = node.perform(action, 1)
                if (action == Message) {
                    assertTrue(inputs.isEmpty())
                    assertTrue(node.actions.isEmpty())
                    assertEquals("  R  ", assertNotNull(sheet).text)
                    sheet.cancel()
                    val next = assertNotNull(node.perform(Message, 1))
                    sheet.choose(1)
                    assertTrue(inputs.isEmpty())
                    repeat(2) { next.choose(1) }
                } else assertNull(sheet)
                assertEquals(listOf<Input>(Input.Choose(option)), inputs)
                assertTrue(node.actions.isEmpty())
            }
        }
    }

    @Test fun restorationDoesNotRepeatArrivalAndAnExactTieTimesOut() {
        val offer = choice.copy(answer = null)
        val binding = replies(offer)
        val first = visit(binding)
        val node = assertNotNull(reader.incoming("C", offer, first))
        assertEquals(listOf(Decline, Message), node.actions)
        node.perform(Answer, 0)
        assertEquals(6, node.ringsLeft())
        assertEquals(1, first.sample(3000))
        assertEquals(5, node.ringsLeft())
        val old = assertNotNull(node.perform(Message, 14999))
        first.loss()
        assertNull(old.text)
        assertNull(node.ringsLeft())
        assertNull(reader.incoming("C", offer, first))
        val next = assertNotNull(reader.incoming("C", offer, visit(binding)))
        node.perform(Decline, 1)
        old.choose(1)
        assertEquals(1, next.ringsLeft())
        assertTrue(inputs.isEmpty())
        val sheet = assertNotNull(next.perform(Message, 0))
        sheet.choose(1)
        assertNull(next.ringsLeft())
        assertEquals(listOf<Input>(Input.Timeout), inputs)
        assertEquals(listOf<Announcement>(Incoming("C", listOf(Decline, Message))), heard)
        assertEquals(Kind.Missed, selected.callLog().entries.single().kind)
    }

    @Test fun shortChoiceRejectsStaleTimingAndCountsOnlyTheAuthorizedCycles() {
        val offer = choice.copy(durationMs = 9000)
        val current = visit(replies(offer))
        assertNull(reader.incoming("C", choice, current))
        assertTrue(heard.isEmpty())
        val node = assertNotNull(reader.incoming("C", offer, current))
        for ((ms, left) in listOf(0L to 3, 2999L to 3, 1L to 2, 3000L to 1, 2999L to 1)) {
            current.sample(ms)
            assertEquals(left, node.ringsLeft())
        }
        assertEquals(1, heard.size)
        node.perform(Answer, 1)
        assertNull(node.ringsLeft())
        assertEquals(listOf<Input>(Input.Timeout), inputs)
    }

    @Test fun equalOpeningsCannotBorrowAnotherHostGrantFocusOrVisit() {
        val other = CallsA11yTest()
        val replyHost = CallsA11yTest()
        selected.accept(staged)
        other.selected.accept(staged)
        val offer = choice.copy(message = null)
        val grant = assertNotNull(host.authorize(staged, offer))
        val foreign = assertNotNull(other.host.authorize(staged, offer.copy(durationMs = 6000)))
        val focus = gain(grant)
        val elsewhere = other.gain(foreign)
        assertNull(reader.incoming("C", foreign, focus))
        assertNull(reader.incoming("C", grant, elsewhere))
        assertNull(reader.incoming("C", choice, replyHost.visit(replyHost.replies())))
        assertTrue(heard.isEmpty())
        val node = assertNotNull(reader.incoming("C", grant, focus))
        assertEquals(6, node.ringsLeft())
        assertEquals(2, assertNotNull(other.reader.incoming("C", foreign, elsewhere)).ringsLeft())
    }

    @Test fun rebuildingTheNodeCannotExposeCoveredActionsOrRepeatTheArrival() {
        val current = visit(replies())
        val first = assertNotNull(reader.incoming("C", choice, current))
        val sheet = assertNotNull(first.perform(Message, 1))
        val rebuilt = assertNotNull(reader.incoming("C", choice, current))
        assertTrue(rebuilt.actions.isEmpty())
        rebuilt.perform(Answer, 1)
        assertTrue(inputs.isEmpty())
        assertEquals(1, heard.size)
        sheet.cancel()
        rebuilt.perform(Decline, 1)
        assertEquals(listOf<Input>(Input.Choose("d")), inputs)
        assertTrue(first.actions.isEmpty())
    }

    @Test fun lapseOnlySpeaksTheFinalDurationAndNote() {
        val event = LengthOnly("l", "c", 7, 400, "  n  ")
        val lapse = CallLapse(reader::ended)
        val window = assertNotNull(lapse.attach(lapse.authorize(event, false), event))
        repeat(3) {
            window.advance(1000)
            assertNotNull(window.frame(reduceMotion = true))
            assertTrue(heard.isEmpty())
        }
        window.advance(1000)
        reader.ended(event.copy())
        assertEquals(listOf<Announcement>(Duration("6:40", "  n  ")), heard)
    }

    @Test fun mutedRingStaysFullScreenWithASlowOrStaticVisual() {
        val current = visit(replies())
        val node = assertNotNull(reader.incoming("C", choice, current))
        val ring = assertNotNull(node.ring(sound = true, ringHaptic = true, reduceMotion = false))
        assertTrue(ring.sound && ring.ringHaptic && ring.fullScreen)
        assertTrue(CallsA11y.PULSE_HZ in 1..2)
        val muted = assertNotNull(node.ring(sound = false, ringHaptic = false, reduceMotion = false))
        assertTrue(muted.fullScreen)
        assertEquals(CallsA11y.PULSE_HZ, muted.pulseHz)
        for ((ms, level) in listOf(0L to 1f, 250L to 0.5f, 250L to 0f, 500L to 1f)) {
            current.sample(ms)
            assertEquals(level, assertNotNull(node.ring(false, false, false)).highlight)
            assertEquals(1f, assertNotNull(node.ring(false, false, true)).highlight)
        }
        assertEquals(1, heard.size)
        val still = assertNotNull(node.ring(sound = false, ringHaptic = false, reduceMotion = true))
        assertTrue(still.fullScreen)
        assertEquals(0, still.pulseHz)
        current.loss()
        assertNull(node.ring(sound = true, ringHaptic = true, reduceMotion = false))
    }
}
