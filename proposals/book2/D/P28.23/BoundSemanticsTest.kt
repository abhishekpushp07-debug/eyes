package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.RealInterruptions.*
import studio.apps.calls.screen.*
import studio.apps.calls.screen.CallReplies.Line
import studio.apps.calls.screen.Control.*
import studio.engine.query.Kind
import studio.engine.session.CallFact.Open
import studio.engine.session.CallSelector
import studio.engine.session.CallState.Ringing
import studio.script.compiler.bind.CallChoiceBinding.Node
import studio.script.compiler.bind.CallChoiceBinding.Option
import studio.script.compiler.bind.CallChoiceBinding.Ring
import studio.script.compiler.bind.CallChoiceBinding.bind
import studio.script.compiler.resolve.CallResolver.Context

/** Standalone harness only. The app consumes the resolved offer without linking the compiler. */
internal class BoundSemanticsTest {
    private val options = listOf(
        Option("  r  ", listOf("message"), say = "  r  "),
        Option("d", listOf("decline")),
        Option("t", listOf("ringout")),
        Option("a", listOf("answer"), target = 0),
    )
    private val bound = assertIs<Ring>(bind("call", "c", options, 12, listOf(Node(Context("c", true)))))
    private val duration = assertNotNull(bound.durationMs)
    private val timeout = assertNotNull(bound.onTimeout)
    private val offer = Offer.Choice(bound.answer?.toString(), bound.decline?.toString(),
        bound.message?.toString(), duration)
    private val label = options[assertNotNull(bound.message)].label
    private val open = Open("r", bound.from, 7, Kind.Incoming, staged = true)
    private val key = Key(10L, open, offer, timeout, directReply = true)
    private val initial = Save(open, Ringing(bound.from), null, 0)
    private val arrivals = mutableSetOf<Long>()
    private val spoken = mutableListOf<CallsA11y.Announcement>()
    private val sent = mutableListOf<Input>()
    private var now = 200L
    private var reads = 0
    private val time = {
        reads++
        now
    }

    private val line = Line(key.occurrence, open.id, assertNotNull(bound.message), open.contact, "chat", label)
    private val journal = object : DeathJournal, ReplyJournal {
        var current: Line? = line
        var original: Line? = line
        var onLookup = {}
        override fun original(key: Key, option: Int) = original?.copy(occurrence = key.occurrence)
        override fun resolve(key: Key, option: Int): Line? {
            assertEquals(bound.message, option)
            onLookup()
            return current
        }
        var value = Receipt(key, initial)
        var stopped: Receipt? = null
        override fun selected() = value
        override fun confirmedStopped() = stopped
        override fun replace(previous: Receipt, next: Receipt): Boolean {
            if (value != previous) return false
            value = next
            return true
        }
    }

    private inner class Writer {
        private val selector = CallSelector().apply { accept(open.copy()) }
        val host = RealInterruptions(selector, { true }) { id, input ->
            assertEquals(open.id, id)
            sent += input
        }
        val reader = CallsA11y(host, EndControl(selector) { _, _ -> fail() }, spoken::add)

        fun attach(visit: RealInterruptions.Visit, selected: Key = key) =
            reader.recovered("C", selected, visit, arrivals::add)

        fun recover(selected: Key = key, saved: Save = initial, dead: Boolean = false) =
            reader.recoverReply(selected, saved, journal, time, dead)
    }

    @Test fun oneNodeKeepsScriptIndicesWhilePresentingControlsInScreenOrder() {
        for ((index, control) in listOf(Message, Decline, null, Answer).withIndex()) {
            val selector = CallSelector().apply { accept(open) }
            val indices = mutableListOf<Int>()
            val host = RealInterruptions(selector, { true }) { id, input ->
                assertEquals("r", id)
                indices += when (input) {
                    is Input.Choose -> input.option.toInt()
                    Input.Timeout -> timeout
                    else -> fail("Unexpected performed input")
                }
            }
            val replies = assertNotNull(CallReplies.authorize(host, open, offer, label, timeout.toString()))
            val visit = assertNotNull(replies.request(assertNotNull(host.save))).apply { gain() }
            val heard = mutableListOf<CallsA11y.Announcement>()
            val reader = CallsA11y(host, EndControl(selector) { _, _ -> fail() }, heard::add)
            val node = assertNotNull(reader.incoming("C", offer, visit))
            assertEquals(listOf(Answer, Decline, Message), node.actions)
            assertEquals(4, node.ringsLeft())
            visit.sample(duration - 1)
            assertEquals(1, node.ringsLeft())
            when (control) {
                null -> node.perform(Answer, 1)
                Message -> {
                    val sheet = assertNotNull(node.perform(Message, 0))
                    assertEquals("  r  ", sheet.text)
                    assertTrue(indices.isEmpty())
                    sheet.choose(0)
                }
                else -> node.perform(control, 0)
            }
            node.perform(Decline, 0)
            assertEquals(listOf(index), indices)
            assertEquals(1, heard.size)
            assertTrue(node.actions.isEmpty())
        }
    }

    @Test fun recoveredActionsKeepOriginalIndicesAndOneDeadlineAcrossBothRolledBackViews() {
        for ((index, control) in listOf(Message, Decline, null, Answer).withIndex()) {
            val selected = key.copy(occurrence = index + 1L)
            journal.value = Receipt(selected, initial)
            journal.current = line.copy(occurrence = selected.occurrence)
            val first = Writer()
            val old = assertNotNull(first.recover(selected))
            assertTrue(old.gain())
            val node = assertNotNull(first.attach(old, selected))
            assertEquals(4, node.ringsLeft())
            now += 4000
            val stale = assertNotNull(node.perform(Message))
            assertEquals(label, stale.text)
            now += 4000
            old.loss()
            val snapshot = journal.value.frame
            assertEquals(8000L, snapshot.activeMs)
            assertNull(stale.text)
            now += 90000
            val saves = List(2) { initial.copy() }
            for (save in saves) assertNull(Writer().host.recover(selected, save, journal, time))
            val rebuilt = Writer()
            val current = assertNotNull(rebuilt.recover(selected, snapshot.copy()))
            assertTrue(current.gain())
            val live = assertNotNull(rebuilt.attach(current, selected))
            assertEquals(listOf(Answer, Decline, Message), live.actions)
            assertEquals(2, live.ringsLeft())
            assertEquals(8000L, assertNotNull(live.ring(false, false, false)).activeMs)
            now += 3999
            assertEquals(3, live.sample())
            assertEquals(1, live.ringsLeft())
            val fresh = assertNotNull(live.perform(Message))
            val before = reads
            node.perform(Decline)
            stale.cancel()
            stale.choose()
            assertNull(node.sample())
            assertEquals(label, fresh.text)
            assertEquals(before, reads)
            assertEquals(index, sent.size)
            if (control == Message) {
                fresh.choose()
            } else if (control == null) {
                now++
                fresh.choose()
            } else {
                fresh.cancel()
                live.perform(control)
            }
            fresh.choose()
            live.perform(Answer)
            assertNull(live.ringsLeft())
            assertEquals(Status.Spent, journal.value.status)
            assertEquals(index + 1, spoken.size)
            assertEquals(index + 1, sent.size)
            assertEquals(if (index == timeout) Input.Timeout else Input.Choose(index.toString()), sent.last())
            for (save in saves) assertNull(Writer().host.recover(selected, save, journal, time))
        }
    }

    @Test fun aCertifiedReplacementCannotInheritASheetOrRepeatItsArrival() {
        val old = Writer()
        val prior = assertNotNull(old.recover())
        assertTrue(prior.gain())
        val node = assertNotNull(old.attach(prior))
        now += duration - 1
        val abandoned = assertNotNull(node.perform(Message))
        val frame = journal.value.frame
        val fresh = Writer()
        assertNull(fresh.recover(saved = frame, dead = true))
        journal.stopped = journal.value.copy()
        val visit = assertNotNull(fresh.recover(saved = frame, dead = true))
        assertTrue(visit.gain())
        val restored = assertNotNull(fresh.attach(visit))
        assertTrue(node.actions.isEmpty())
        assertNull(abandoned.text)
        val cancel = assertNotNull(restored.perform(Message))
        val duplicate = assertNotNull(fresh.attach(visit))
        assertTrue(duplicate.actions.isEmpty())
        cancel.cancel()
        val latest = assertNotNull(duplicate.perform(Message))
        now++
        val before = reads
        cancel.cancel()
        cancel.choose()
        abandoned.choose()
        duplicate.perform(Decline)
        assertEquals(before, reads)
        assertTrue(sent.isEmpty())
        assertEquals(label, latest.text)
        latest.cancel()
        assertEquals(before + 1, reads)
        assertEquals(listOf<Input>(Input.Timeout), sent)
        assertEquals(1, spoken.size)
    }

    @Test fun mismatchedAuthorityUnknownHistoryAndMissingLabelCannotExposeOrAnnounce() {
        val writer = Writer()
        val visit = assertNotNull(writer.recover())
        assertNull(writer.attach(visit))
        assertTrue(visit.gain())
        assertNull(Writer().attach(visit))
        assertNull(writer.attach(visit, key.copy(occurrence = 11)))
        assertNull(writer.attach(visit, key.copy(offer = offer.copy(answer = "1", decline = "3"))))
        assertNull(writer.attach(visit, key.copy(onTimeout = 3)))
        assertNull(writer.reader.recovered("C", key, visit) { null })
        assertTrue(spoken.isEmpty())
        assertTrue(arrivals.isEmpty())
        val node = assertNotNull(writer.attach(visit))
        val sheet = assertNotNull(node.perform(Message))
        journal.value = journal.value.copy(key = key.copy(occurrence = 11))
        assertTrue(node.actions.isEmpty())
        assertNull(sheet.text)
        sheet.choose()
        assertTrue(sent.isEmpty())
    }

    @Test fun onlyTheJournalThatRecoveredTheVisitCanExposeMessage() {
        val other = object : ReplyJournal by journal {
            override fun resolve(key: Key, option: Int) = line.copy(thread = "different")
        }
        val writer = Writer()
        val visit = assertNotNull(writer.reader.recoverReply(key, initial, other, time))
        assertNull(writer.recover())
        assertTrue(visit.gain())
        val node = assertNotNull(writer.attach(visit))
        assertEquals(listOf(Answer, Decline), node.actions)
        assertEquals(CallsA11y.Incoming("C", node.actions), spoken.single())
        assertNull(node.perform(Message))
        now += duration
        node.sample()
        assertEquals(listOf<Input>(Input.Timeout), sent)
    }

    @Test fun unmarkedOrExternallyRecoveredMessagesCannotFallBackToALabel() {
        for (marked in listOf(false, true)) {
            val selected = key.copy(directReply = marked)
            journal.value = Receipt(selected, initial)
            val writer = Writer()
            if (!marked) assertNull(writer.recover(selected))
            val visit = assertNotNull(writer.host.recover(selected, initial, journal, time))
            assertTrue(visit.gain())
            val node = assertNotNull(writer.attach(visit, selected))
            assertEquals(listOf(Answer, Decline), node.actions)
            assertNull(node.perform(Message))
            visit.loss()
        }
        assertTrue(sent.isEmpty())
        assertEquals(1, spoken.size)
    }

    @Test fun invalidOriginalCannotAdvertiseAnActionEvenWhenTheCurrentLookupAgrees() {
        val writer = Writer()
        val visit = assertNotNull(writer.recover())
        assertTrue(visit.gain())
        for (bad in listOf(null, line.copy(ringId = "wrong"), line.copy(option = timeout),
            line.copy(contact = "other"), line.copy(thread = " "), line.copy(text = " "))) {
            journal.original = bad
            journal.current = bad
            val node = assertNotNull(writer.attach(visit))
            assertEquals(listOf(Answer, Decline), node.actions)
            assertNull(node.perform(Message))
        }
        assertEquals(1, spoken.size)
        assertEquals(1, reads)
        assertNotNull(writer.attach(visit)).perform(Answer)
        assertEquals(listOf<Input>(Input.Choose("3")), sent)
    }

    @Test fun recheckTheCallerAndExactWordingAfterAnnouncementAndWhileCovered() {
        val writer = Writer()
        val visit = assertNotNull(writer.recover())
        assertTrue(visit.gain())
        val node = assertNotNull(writer.attach(visit))
        assertEquals(CallsA11y.Incoming("C", listOf(Answer, Decline, Message)), spoken.single())
        for (bad in listOf(null, line.copy(occurrence = 42), line.copy(thread = "other"),
            line.copy(contact = "b"), line.copy(text = label.trim()))) {
            journal.current = bad
            val before = reads
            assertEquals(listOf(Answer, Decline), node.actions)
            assertEquals(node.actions, node.description.actions)
            assertNull(node.perform(Message))
            assertEquals(before, reads)
            journal.current = line
            val sheet = assertNotNull(node.perform(Message))
            assertEquals(label, sheet.text)
            assertTrue(node.actions.isEmpty())
            assertEquals(before + 1, reads)
            journal.current = bad
            assertNull(sheet.text)
            sheet.choose()
            assertEquals(before + 1, reads)
            sheet.cancel()
            assertEquals(before + 2, reads)
            assertTrue(sent.isEmpty())
        }
        node.perform(Decline)
        assertEquals(listOf<Input>(Input.Choose("1")), sent)
        assertEquals(1, spoken.size)
    }

    @Test fun changingSelectionDuringLookupRevokesEveryActionWithoutReadingTheClock() {
        val writer = Writer()
        val visit = assertNotNull(writer.recover())
        assertTrue(visit.gain())
        val node = assertNotNull(writer.attach(visit))
        journal.onLookup = { journal.value = journal.value.copy(revision = 99) }
        assertTrue(node.actions.isEmpty())
        node.perform(Answer)
        assertTrue(sent.isEmpty())
        assertEquals(1, reads)
    }
}
