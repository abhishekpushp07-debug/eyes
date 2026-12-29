package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.CallsA11y.*
import studio.apps.calls.RealInterruptions.*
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

    private val key = Key(41, open, null)
    private val initial = Save(open, CallState.Connected("c", 59900, "c"), "one", 150)
    private val journal = object : DeathJournal {
        var receipt = Receipt(key, initial)
        var stopped: Receipt? = null
        override fun selected() = receipt
        override fun confirmedStopped() = stopped
        override fun replace(previous: Receipt, next: Receipt): Boolean {
            if (receipt != previous) return false
            receipt = next
            return true
        }
    }
    private var now = 50L
    private var reads = 0
    private var silences = 0
    private val claims = mutableSetOf<Pair<Long, String>>()
    private val line = Caption(open.id, "c", "  x  ")
    private val clock = {
        reads++
        now
    }

    private inner class Writer(frame: Save = journal.receipt.frame) {
        val view = CallSelector().apply {
            accept(open)
            accept(Answered(open.id))
            val state = assertIs<CallState.Connected>(frame.state)
            accept(Position(open.id, state.elapsedMs, state.speaking))
        }
        val focus = RealInterruptions(view, {
            if (it == null) silences++
            true
        }) { _, _ -> fail() }
        val issuer = EndControl(view) { id, act ->
            assertEquals(open.id, id)
            assertEquals("e", act)
            assertEquals(Status.Spent, journal.receipt.status)
            assertTrue(focus.paused)
            ends++
        }
        val semantics = CallsA11y(focus, issuer, heard::add)
        var waiting: EndControl.Grant? = null
        fun endFor(visit: Visit) = semantics.recoveredEnd(journal.receipt.key, visit, view) { waiting }
        fun speak(visit: Visit) = semantics.recoveredCaption(journal.receipt.key, visit, { k, id ->
            assertEquals(journal.receipt.key, k)
            assertEquals(journal.receipt.frame.lineId, id)
            line
        }) { occurrence, id -> claims.add(occurrence to id) }
    }

    @Test fun rolledBackViewsCannotRepeatLinesOrAddThePausedIntervalToAnAuthorizedEnd() {
        val old = Writer()
        val first = assertNotNull(old.focus.recover(key, initial, journal, clock))
        assertTrue(first.gain())
        old.speak(first)
        old.waiting = old.issuer.authorize(AwaitingHand(open, Hand.CallEnd, "e"))
        val stale = assertNotNull(old.endFor(first))
        now += 50
        first.loss()
        now += 90000
        repeat(2) { assertNull(Writer(initial).focus.recover(key, initial.copy(), journal, clock)) }
        val next = Writer()
        val resumed = assertNotNull(next.focus.recover(key, journal.receipt.frame, journal, clock))
        assertTrue(resumed.gain())
        next.speak(resumed)
        assertEquals(1, heard.size)
        assertNull(next.endFor(resumed))
        next.waiting = old.waiting
        assertNull(next.endFor(resumed))
        next.waiting = next.issuer.authorize(AwaitingHand(open, Hand.CallEnd, "e"))
        val detached = assertNotNull(next.endFor(resumed))
        detached.detach()
        val action = assertNotNull(next.endFor(resumed))
        assertNull(next.endFor(resumed))
        val before = reads
        stale.end()
        detached.end()
        assertEquals(before, reads)
        assertEquals(0, ends)
        assertEquals("0:59", next.view.connected(open, listOf(line))?.time)
        now += 50
        repeat(2) { action.end() }
        assertFalse(action.enabled)
        assertEquals(before + 1, reads)
        assertEquals(1, ends)
        assertEquals(2, silences)
        assertEquals(250L, journal.receipt.frame.activeMs)
        assertEquals("1:00", next.view.connected(open, listOf(line))?.time)
        val terminal = journal.receipt.frame
        repeat(2) { assertNull(Writer().focus.recover(key, terminal.copy(), journal, clock)) }
    }

    @Test fun committedIdentitySurvivesDeathAndDistinguishesEqualWordsAtTheSameTime() {
        val first = Writer()
        val prior = assertNotNull(first.focus.recover(key, initial, journal, clock))
        assertTrue(prior.gain())
        first.speak(prior)
        first.waiting = first.issuer.authorize(AwaitingHand(open, Hand.CallEnd, "e"))
        val old = assertNotNull(first.endFor(prior))
        val next = Writer()
        assertNull(next.focus.recoverAfterDeath(key, initial, journal, clock))
        journal.stopped = journal.receipt.copy()
        val current = assertNotNull(next.focus.recoverAfterDeath(key, initial, journal, clock))
        assertTrue(current.gain())
        old.end()
        first.speak(prior)
        next.speak(current)
        assertEquals(1, heard.size)
        assertEquals(0, ends)
        current.loss()
        // The director commits a second line at the same offset, then selects a new occurrence.
        for ((occurrence, id) in listOf(41L to "two", 42L to "one")) {
            val selectedKey = key.copy(occurrence = occurrence)
            val frame = initial.copy(lineId = id)
            journal.receipt = Receipt(selectedKey, frame, journal.receipt.revision + 1)
            val fresh = Writer()
            val visit = assertNotNull(fresh.focus.recover(selectedKey, frame, journal, clock))
            assertTrue(visit.gain())
            repeat(2) { fresh.speak(visit) }
            visit.loss()
        }
        assertEquals(listOf(41L to "one", 41L to "two", 42L to "one"), claims.toList())
        assertEquals(List<Announcement>(3) { PoliteLine("c", "  x  ") }, heard)
    }

    @Test fun mismatchedRowsUnknownClaimsAndWithdrawnPromptsStaySilentAndSpendNoTime() {
        val writer = Writer()
        val visit = assertNotNull(writer.focus.recover(key, initial, journal, clock))
        assertTrue(visit.gain())
        val reader = writer.semantics
        reader.recoveredCaption(key.copy(occurrence = 42), visit, { _, _ -> fail() }) { _, _ -> fail() }
        for (row in listOf(null, line.copy(speaker = "z"), line.copy(occurrence = "z"), line.copy(words = " "))) {
            reader.recoveredCaption(key, visit, { _, _ -> row }) { _, _ -> fail() }
        }
        reader.recoveredCaption(key, visit, { _, _ -> line }) { _, _ -> null }
        assertTrue(heard.isEmpty())
        assertNull(reader.recoveredEnd(key, visit, Writer().view) { fail() })
        writer.waiting = writer.issuer.authorize(AwaitingHand(open, Hand.CallEnd, "e"))
        val foreign = Writer()
        val mismatched = CallsA11y(writer.focus, foreign.issuer, heard::add)
        val grant = assertNotNull(foreign.issuer.authorize(AwaitingHand(open, Hand.CallEnd, "e")))
        assertNull(mismatched.recoveredEnd(key, visit, writer.view) { grant })
        val action = assertNotNull(writer.endFor(visit))
        val original = writer.waiting
        writer.waiting = null
        action.end()
        writer.waiting = original
        writer.issuer.withdraw(assertNotNull(original))
        action.end()
        assertEquals(1, reads)
        assertEquals(0, ends)
        assertTrue(visit.matches(writer.focus, key))
    }
}
