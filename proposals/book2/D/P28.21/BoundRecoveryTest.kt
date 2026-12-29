package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.RealInterruptions.*
import studio.apps.calls.screen.*
import studio.apps.calls.screen.CallReplies.Line
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector
import studio.engine.session.CallState.*
import studio.media.call.*
import studio.script.compiler.bind.CallChoiceBinding.Node
import studio.script.compiler.bind.CallChoiceBinding.Option
import studio.script.compiler.bind.CallChoiceBinding.Ring
import studio.script.compiler.bind.CallChoiceBinding.bind
import studio.script.compiler.resolve.CallResolver.Context

/** Isolated harness. The app receives resolved indices and timing, never a compiler dependency. */
internal class BoundRecoveryTest {
    private val open = Open("r", "c", 42, Kind.Incoming, staged = true)
    private val mixes = mutableListOf<CallMix>()
    private val audio = CallAudio(VoicePath(), mixes::add)
    private val call = CallOccurrence(true, "tone").also { audio.select(it) }
    private var now = 1234L
    private val commits = mutableListOf<Int>()

    private fun writer(selected: CallSelector, bound: Ring) =
        RealInterruptions(selected, { if (it == null) audio.pause(call) else audio.resumeRing(call) }) { id, input ->
            assertEquals(open.id, id)
            commits += when (input) {
                is Input.Choose -> input.option.toInt()
                Input.Timeout -> assertNotNull(bound.onTimeout)
                else -> fail()
            }
        }

    @Test fun fiveDeadlinesKeepOriginalIndicesAndResumeWithAnEntireCycle() {
        val options = listOf(
            Option("a", listOf("decline")), Option("b", listOf("ringout")),
            Option("c", listOf("message"), say = "c"), Option("d", listOf("answer"), target = 0),
        )
        for (seconds in 6..18 step 3) for (expected in options.indices) {
            commits.clear()
            mixes.clear()
            val bound = assertIs<Ring>(bind("call", "c", options, seconds, listOf(Node(Context("c", true)))))
            val offer = Offer.Choice(bound.answer?.toString(), bound.decline?.toString(),
                bound.message?.toString(), assertNotNull(bound.durationMs))
            val key = Key(10L * seconds + expected, open, offer, bound.onTimeout)
            val frame = Save(open, Ringing("c"), null, 0)
            val journal = object : Journal {
                var value = Receipt(key, frame)
                override fun selected() = value
                override fun replace(previous: Receipt, next: Receipt): Boolean {
                    if (previous != value) return false
                    value = next
                    return true
                }
            }
            fun restore(save: Save) = writer(CallSelector().apply { accept(open.copy()) }, bound)
                .recover(key, save, journal) { now }
            val first = assertNotNull(restore(frame))
            assertTrue(first.gain())
            now += 134
            assertEquals("2", first.sample(Control.Message))
            now += 3000
            first.loss()
            val checkpoint = journal.value.frame.copy()
            assertEquals(3134L, checkpoint.activeMs)
            assertEquals(Ringing("c"), checkpoint.state)
            assertEquals(CallMix(), mixes.last())
            now += 90000
            first.confirm()
            assertNull(restore(frame))
            val next = assertNotNull(restore(checkpoint))
            assertTrue(next.gain())
            assertEquals(CallMix(cueLoop = "tone", ringHaptic = true), mixes.last())
            assertEquals(2, mixes.count { it.ringHaptic })
            now += seconds * 1000L - 3135
            next.sample()
            assertTrue(commits.isEmpty())
            when (expected) {
                0 -> next.sample(Control.Decline)
                1 -> {
                    now++
                    next.sample(Control.Answer)
                }
                2 -> {
                    assertEquals("2", next.sample(Control.Message))
                    next.confirm()
                }
                3 -> next.sample(Control.Answer)
            }
            assertEquals(Status.Spent, journal.value.status)
            assertNull(restore(checkpoint.copy()))
            next.sample(Control.Answer)
            assertEquals(listOf(expected), commits)
            assertEquals(CallMix(), mixes.last())
        }
    }

    private val words = "  Q · 9  "
    private val options = listOf(
        Option("t", listOf("ringout")), Option("d", listOf("decline")),
        Option(words, listOf("message"), say = words),
    )
    private val ring = assertIs<Ring>(bind("call", "c", options, 9))
    private val offer = Offer.Choice(
        null, ring.decline.toString(), ring.message.toString(), assertNotNull(ring.durationMs),
    )
    private val key = Key(7, open, offer, ring.onTimeout, directReply = true)
    private val start = Save(open, Ringing("c"), null, 0)
    private val expected = Line(7, "r", 2, "c", "chat-2", options[2].label)
    private val inputs = mutableListOf<Input>()
    private var onStop = {}
    private val journal = object : ReplyJournal, DeathJournal {
        var value = Receipt(key, start)
        var dead: Receipt? = null
        var bound: Line? = expected
        var current: Line? = expected
        var onLookup = {}
        var onSpent = { true }

        override fun selected() = value
        override fun confirmedStopped() = dead
        override fun original(key: Key, option: Int) = bound
        override fun resolve(key: Key, option: Int): Line? {
            assertEquals(this@BoundRecoveryTest.key, key)
            assertEquals(ring.message, option)
            onLookup()
            return current
        }

        override fun replace(previous: Receipt, next: Receipt): Boolean {
            if (value != previous) return false
            assertEquals(previous.revision + 1, next.revision)
            value = next
            return next.status != Status.Spent || onSpent()
        }
    }

    private fun fresh(selector: CallSelector = CallSelector().apply { accept(open.copy()) }) =
        RealInterruptions(selector, {
            if (it == null) {
                onStop()
                audio.pause(call)
            } else audio.resumeRing(call)
        }) { id, input ->
            assertEquals(open.id, id)
            assertEquals(Status.Spent, journal.value.status)
            assertEquals(CallMix(), mixes.last())
            inputs.add(input)
        }

    private fun resumed(source: Journal = journal) =
        assertNotNull(fresh().recover(key, journal.value.frame.copy(), source) { now }).apply { assertTrue(gain()) }

    private fun interrupted(): Visit.DirectSheet {
        val first = resumed()
        now += 3000
        val sheet = assertNotNull(first.openReply())
        assertEquals(words, sheet.text)
        now += 500
        first.loss()
        assertNull(sheet.text)
        assertEquals(Status.Paused, journal.value.status)
        assertEquals(start.copy(activeMs = 3500), journal.value.frame)
        now += 90000
        return sheet
    }

    private fun coveredDeadline(lastTick: Long, loss: Boolean) {
        val stale = interrupted()
        val saved = journal.value.frame
        val selector = CallSelector().apply { accept(open.copy()) }
        val host = fresh(selector)
        val heard = mutableListOf<CallsA11y.Announcement>()
        val reader = CallsA11y(host, EndControl(selector) { _, _ -> fail() }, heard::add)
        var reads = 0
        now = 0 // The fresh clock has a new origin. Only the committed 3,500 ms prefix carries over.
        val visit = assertNotNull(reader.recoverReply(key, saved, journal, { now.also { reads++ } }))
        assertTrue(visit.gain())
        val node = assertNotNull(reader.recovered(open.contact, key, visit) { true })
        assertEquals(CallsA11y.Incoming(open.contact, listOf(Control.Decline, Control.Message)), heard.single())
        now = 5499
        val sheet = assertNotNull(node.perform(Control.Message))
        assertEquals(words, sheet.text)
        assertEquals(8999L, journal.value.frame.activeMs)
        assertEquals(1, node.ringsLeft())
        assertEquals(CallMix(cueLoop = "tone", ringHaptic = true), mixes.last())
        now = lastTick
        journal.current = null
        assertTrue(node.actions.isEmpty())
        assertNull(sheet.text)
        sheet.choose()
        assertEquals(2, reads)
        if (loss) visit.loss() else assertNull(node.sample())
        stale.choose()
        sheet.cancel()
        visit.loss()
        assertNull(node.sample())
        assertEquals(3, reads)
        assertEquals(start.copy(activeMs = 9000), journal.value.frame)
        assertEquals(Status.Spent, journal.value.status)
        assertEquals(listOf<Input>(Input.Timeout), inputs)
        assertEquals(listOf(true, false, true, false), mixes.map { it.ringHaptic })
        assertEquals(CallMix(), mixes.last())
        for (copy in listOf(saved, start)) assertNull(fresh().recover(key, copy, journal) { now })
    }

    @Test fun coveredTickAtDeadlineStopsBothCuesWithoutTheLostBinding() = coveredDeadline(5500, false)

    @Test fun lateFocusLossSpendsOnlyTheRemainingRingBudget() = coveredDeadline(5637, true)

    @Test fun maximumClockSampleCannotOverflowTheRestoredRing() = coveredDeadline(Long.MAX_VALUE, false)

    @Test fun sameCallerReplacementDuringStopCannotReceiveTheOldTimeout() {
        val selector = CallSelector().apply { accept(open) }
        val visit = assertNotNull(fresh(selector).recover(key, start, journal) { now })
        assertTrue(visit.gain())
        val sheet = assertNotNull(visit.openReply())
        onStop = {
            selector.accept(Resolve(open.id, Kind.Missed))
            selector.accept(open.copy(id = "next"))
        }
        now += 9000
        visit.loss()
        sheet.choose()
        assertEquals("next", selector.ringingId)
        assertEquals(Status.Spent, journal.value.status)
        assertEquals(CallMix(), mixes.last())
        assertTrue(inputs.isEmpty())
        assertNull(fresh().recover(key, start, journal) { now })
    }

    @Test fun coldReplyRequiresAnotherGestureAndUsesTheOriginalIndexOnlyOnce() {
        val stale = interrupted()
        val saved = journal.value.frame
        assertNull(fresh().recover(key, start, journal) { now })
        assertNull(fresh().recover(key.copy(directReply = false), saved, journal) { now })
        val rival = assertNotNull(fresh().recover(key, saved.copy(), journal) { now })
        val host = fresh()
        val visit = assertNotNull(host.recover(key, saved.copy(), journal) { now })
        assertTrue(visit.gain())
        assertFalse(rival.gain())
        assertNull(CallReplies.authorize(host, key, { key }) { _, _ -> expected })
        assertNull(visit.reply)
        assertNull(visit.sample(Control.Message))
        assertNull(visit.reply)
        val closed = assertNotNull(visit.openReply())
        closed.cancel()
        val sheet = assertNotNull(visit.openReply())
        now += 5499
        closed.choose()
        stale.cancel()
        stale.choose()
        visit.cancel()
        visit.confirm()
        assertEquals(words, sheet.text)
        assertTrue(inputs.isEmpty())
        assertEquals(saved, journal.value.frame)
        repeat(2) { sheet.choose() }
        assertEquals(8999L, journal.value.frame.activeMs)
        assertEquals(listOf<Input>(Input.Choose("2")), inputs)
        assertEquals(2, mixes.count { it.ringHaptic })
        for (copy in listOf(saved, journal.value.frame)) assertNull(fresh().recover(key, copy, journal) { now })
    }

    @Test fun missingLookupCannotDowngradeToLegacyMessageOrBlockTheDeadline() {
        interrupted()
        val unbound = object : Journal by journal {}
        val current = resumed(unbound)
        assertNull(current.openReply())
        assertNull(current.sample(Control.Message))
        current.confirm()
        now += 5500
        current.sample()
        assertEquals(listOf<Input>(Input.Timeout), inputs)
        assertEquals(9000L, journal.value.frame.activeMs)
    }

    @Test fun changedDirectMappingCannotRenderOrConfirmEvenWhileTheSheetIsOpen() {
        interrupted()
        val current = resumed()
        val bad = listOf(
            null, expected.copy(occurrence = 8), expected.copy(ringId = "s"), expected.copy(option = 1),
            expected.copy(contact = "b"), expected.copy(thread = "chat-1"), expected.copy(text = words.trim()),
        )
        for (line in bad) {
            journal.current = line
            assertNull(current.openReply())
            journal.current = expected
            val sheet = assertNotNull(current.openReply())
            journal.current = line
            assertNull(sheet.text)
            sheet.choose()
            current.confirm()
            sheet.cancel()
        }
        assertTrue(inputs.isEmpty())
        current.sample(Control.Decline)
        assertEquals(listOf<Input>(Input.Choose("1")), inputs)
    }

    @Test fun invalidOriginalAndChangingSelectionDuringLookupCannotOpen() {
        interrupted()
        val current = resumed()
        for (line in listOf(null, expected.copy(option = 0), expected.copy(thread = " "), expected.copy(text = ""))) {
            journal.bound = line
            journal.current = line
            assertNull(current.openReply())
        }
        journal.bound = expected
        journal.current = expected
        journal.onLookup = { journal.value = journal.value.copy(key = key.copy(occurrence = 8)) }
        assertNull(current.openReply())
        assertNull(current.reply)
        assertTrue(inputs.isEmpty())
    }

    @Test fun certifiedDeathCannotRestoreTheSheetAndAnExactTieTimesOut() {
        val first = resumed()
        now += 8999
        val stale = assertNotNull(first.openReply())
        val saved = journal.value.frame
        assertNull(fresh().recoverAfterDeath(key, saved, journal) { now })
        assertTrue(audio.pause(call))
        journal.dead = journal.value
        now += 90000
        val current = assertNotNull(fresh().recoverAfterDeath(key, saved.copy(), journal) { now })
        assertTrue(current.gain())
        assertNull(current.reply)
        val sheet = assertNotNull(current.openReply())
        assertNull(stale.text)
        stale.choose()
        now++
        sheet.choose()
        assertEquals(listOf<Input>(Input.Timeout), inputs)
        assertEquals(9000L, journal.value.frame.activeMs)
    }

    @Test fun changingThreadDuringSilenceConsumesTheReceiptWithoutSending() {
        interrupted()
        val saved = journal.value.frame
        val sheet = assertNotNull(resumed().openReply())
        onStop = { journal.current = expected.copy(thread = "chat-1") }
        repeat(2) { sheet.choose() }
        assertTrue(inputs.isEmpty())
        assertEquals(Status.Spent, journal.value.status)
        assertNull(fresh().recover(key, saved, journal) { now })
    }

    @Test fun uncertainTerminalWriteNeverRetriesFromEitherCheckpoint() {
        interrupted()
        val saved = journal.value.frame
        val sheet = assertNotNull(resumed().openReply())
        now++
        journal.onSpent = { false }
        repeat(2) { sheet.choose() }
        assertTrue(inputs.isEmpty())
        assertEquals(Status.Spent, journal.value.status)
        for (copy in listOf(saved, journal.value.frame)) assertNull(fresh().recover(key, copy, journal) { now })
    }
}
