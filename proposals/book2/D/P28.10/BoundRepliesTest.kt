package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.RealInterruptions.*
import studio.apps.calls.log.CallLogScreen
import studio.apps.calls.log.CallLogScreen.Glyph
import studio.apps.calls.screen.*
import studio.apps.calls.screen.CallReplies.Line
import studio.engine.query.Kind
import studio.engine.session.CallFact.Open
import studio.engine.session.CallFact.Resolve
import studio.engine.session.CallSelector
import studio.media.call.*
import studio.script.compiler.bind.CallChoiceBinding.Option
import studio.script.compiler.bind.CallChoiceBinding.Ring
import studio.script.compiler.bind.CallChoiceBinding.bind

/** Cross-module probe. One writer owns the choice and history outside both copies. */
internal class BoundRepliesTest {
    private val label = "  Q · 9  "
    private val options = listOf(
        Option("t", listOf("ringout")), Option("d", listOf("decline")),
        Option(label, listOf("message"), say = label),
    )
    private val ring = assertIs<Ring>(bind("call", "c", options, 9))
    private val offer = Offer.Choice(null, ring.decline.toString(), ring.message.toString(), assertNotNull(ring.durationMs))
    private val open = Open("r", ring.from, 90, Kind.Incoming, staged = true)
    private val key = Key(7, open, offer, ring.onTimeout)
    private var authority: Key? = key
    private val direct = mapOf("c" to "chat-2", "b" to "chat-1")
    private val selected = CallSelector().apply { accept(open) }
    private val pending = selected.callLog()
    private val requests = mutableListOf<Input>()
    private val host = RealInterruptions(selected, { true }) { id, input ->
        assertEquals(open.id, id)
        requests.add(input)
    }
    private val log = CallLogScreen(selected, CallLogScreen.App("p", "i"), { 1 }, { it }) { kind, _ -> kind.name }
    private val expected = Line(7, "r", 2, "c", "chat-2", label)

    private fun resolve(k: Key, index: Int): Line? {
        if (k != key || index != ring.message) return null
        val option = options[index]
        if (option.say != option.label) return null
        return Line(k.occurrence, k.open.id, index, ring.from, direct.getValue(ring.from), option.label)
    }

    private fun authorize() = CallReplies.authorize(host, key, { authority }, ::resolve)
    private fun visit(binding: CallReplies) =
        assertNotNull(binding.request(assertNotNull(host.save).copy())).apply { gain() }

    // A synthetic engine decision is separate from the request. The latter can remain uncommitted.
    private data class Decision(val index: Int, val fact: Resolve, val line: Line?)
    private var decision: Decision? = null
    private fun thread(id: String) = listOfNotNull(decision?.line).filter { it.thread == id }

    private fun commit(): Decision {
        assertNull(decision)
        assertEquals(key, authority)
        val index = when (val input = requests.single()) {
            is Input.Choose -> input.option.toInt()
            Input.Timeout -> assertNotNull(ring.onTimeout)
            else -> fail()
        }
        val role = options[index].roles.single()
        val line = if (role == "message") {
            Line(key.occurrence, open.id, index, open.contact, direct.getValue(open.contact),
                assertNotNull(options[index].say))
        } else null
        val fact = Resolve(open.id, if (role == "ringout") Kind.Missed else Kind.Declined)
        return Decision(index, fact, line).also {
            selected.accept(fact)
            decision = it
            authority = null
        }
    }

    private fun recents(glyph: Glyph, badge: Int) {
        val copy = CallSelector().apply { accept(open.copy()) }
        val grant = assertNotNull(log.authorize("visit"))
        assertNull(log.attach(grant, copy))
        copy.accept(assertNotNull(decision).fact)
        val frame = assertNotNull(log.attach(grant, copy))
        val row = frame.days.single().rows.single()
        assertEquals(selected.callLog().entries.single(), row.latest.entry)
        assertEquals(glyph, row.glyph)
        assertEquals(badge, frame.badge)
        frame.visible()
        assertEquals(0, frame.badge)
        val page = assertNotNull(frame.openContact(open.id))
        assertEquals(ring.from, page.contact)
        assertEquals(row.latest, page.calls.single())
    }

    @Test fun confirmedOriginalOptionWaitsForBothCommittedProjections() {
        val binding = assertNotNull(authorize())
        val first = visit(binding)
        val stale = assertNotNull(first.press(3000, Control.Message))
        first.loss()
        val resumed = visit(binding)
        val sheet = assertNotNull(resumed.press(5999, Control.Message))
        assertEquals(label, sheet.text)
        stale.choose(1)
        assertTrue(requests.isEmpty())
        repeat(2) { sheet.choose(0) }
        assertEquals(listOf<Input>(Input.Choose("2")), requests)
        assertFalse(binding.delivered(selected.callLog(), thread("chat-2").singleOrNull()))
        assertEquals(pending.entries, selected.callLog().entries)
        assertEquals(2, commit().index)
        val line = thread("chat-2").single()
        assertEquals(expected, line)
        assertTrue(thread("chat-1").isEmpty())
        assertFalse(binding.delivered(pending, line))
        assertTrue(binding.delivered(selected.callLog(), line))
        recents(Glyph.Declined, 0)
    }

    @Test fun declineAndUnrelatedLinesCannotStandInForAReply() {
        val binding = assertNotNull(authorize())
        visit(binding).press(8999, Control.Decline)
        assertEquals(listOf<Input>(Input.Choose("1")), requests)
        assertEquals(1, commit().index)
        assertTrue(thread("chat-2").isEmpty())
        val log = selected.callLog()
        assertFalse(binding.delivered(log, null))
        for (other in mismatches()) assertFalse(binding.delivered(log, other))
        recents(Glyph.Declined, 0)
    }

    @Test fun exactTieCommitsOriginalTimeoutAndOneUnseenMiss() {
        val binding = assertNotNull(authorize())
        assertNotNull(visit(binding).press(8999, Control.Message)).choose(1)
        assertEquals(listOf<Input>(Input.Timeout), requests)
        assertNull(binding.missed(selected.callLog(), "m"))
        assertEquals(0, commit().index)
        assertTrue(thread("chat-2").isEmpty())
        assertEquals("m", binding.missed(selected.callLog(), "m"))
        assertFalse(binding.delivered(selected.callLog(), expected))
        recents(Glyph.Missed, 1)
    }

    @Test fun noAcknowledgementDoesNotReleaseAgainFromEitherSave() {
        val binding = assertNotNull(authorize())
        val copies = List(2) { assertNotNull(host.save).copy() }
        val sheet = assertNotNull(visit(binding).press(0, Control.Message))
        sheet.choose(1)
        for (save in copies) {
            assertNull(binding.request(save))
            assertNull(authorize())
            sheet.choose(9000)
        }
        assertEquals(listOf<Input>(Input.Choose("2")), requests)
        assertTrue(thread("chat-2").isEmpty())
        assertFalse(binding.delivered(selected.callLog(), null))
        assertEquals(pending.entries, selected.callLog().entries)
    }

    private fun mismatches() = listOf(
        expected.copy(occurrence = 6), expected.copy(ringId = "s"), expected.copy(option = 1),
        expected.copy(contact = "b"), expected.copy(thread = "chat-1"), expected.copy(text = label.trim()),
    )

    @Test fun invalidMappingHoldsBeforeIssuingTheOneGrant() {
        assertNull(CallReplies.authorize(host, key, { authority }) { _, _ -> null })
        for (line in mismatches().take(4) + expected.copy(thread = "") + expected.copy(text = " ")) {
            assertNull(CallReplies.authorize(host, key, { authority }) { _, _ -> line })
        }
        for (bad in listOf(key.copy(onTimeout = 2), key.copy(offer = offer.copy(message = "02")))) {
            assertNull(CallReplies.authorize(host, bad, { bad }) { _, _ -> fail() })
        }
        assertNull(host.save)
        assertNotNull(authorize())
    }

    @Test fun identicalOpeningCannotSubstituteAnEarlierOrChangedOccurrence() {
        val other = key.copy(occurrence = 8)
        assertNull(CallReplies.authorize(host, key, { other }) { _, _ -> fail() })
        assertNull(CallReplies.authorize(host, key, { authority }) { _, _ ->
            authority = other
            expected
        })
        assertNull(host.save)
        assertNull(authorize())
    }

    private val indexed = key.copy(directReply = true)

    @Test fun freshWriterCannotBypassTheJournalForAnIndexedRecovery() {
        assertNull(CallReplies.authorize(host, indexed, { indexed }) { _, _ -> expected })
        assertNull(host.save)
        assertTrue(requests.isEmpty())
    }

    private inner class Recovery : ReplyJournal {
        val start = Save(open, selected.call, null, 0)
        val saved = start.copy(activeMs = 3500)
        var receipt = Receipt(indexed, start)
        var current: Line? = expected
        var atSpend = {}
        var acknowledgeSpend = true
        var afterSubmit = {}
        val released = mutableListOf<Pair<Key, Input>>()
        var now = 0L
        val mixes = mutableListOf<CallMix>()
        val audio = CallAudio(VoicePath(), mixes::add)
        val incoming = CallOccurrence(true, "tone").also { assertTrue(audio.select(it)) }
        val stops = mutableListOf<Boolean>()

        override fun selected() = receipt
        override fun original(key: Key, option: Int) = expected.copy(occurrence = key.occurrence)
        override fun resolve(key: Key, option: Int) = current
        override fun replace(previous: Receipt, next: Receipt): Boolean {
            if (previous != receipt) return false
            assertEquals(previous.revision + 1, next.revision)
            receipt = next
            if (next.status == Status.Spent && next.key == indexed) {
                assertEquals(listOf(true, true), stops)
                assertEquals(CallMix(), mixes.last())
                assertTrue(requests.isEmpty())
                atSpend()
                return acknowledgeSpend
            }
            return true
        }

        fun restore(frame: Save, owner: Key = indexed, call: CallOccurrence = incoming) =
            RealInterruptions(CallSelector().apply { accept(open) }, {
                if (it == null) audio.pause(call).also(stops::add) else audio.resumeRing(call)
            }) { id, input ->
                assertEquals(open.id, id)
                assertEquals(owner, receipt.key)
                assertEquals(Status.Spent, receipt.status)
                assertEquals(CallMix(), mixes.last())
                released.add(owner to input)
                requests.add(input)
                afterSubmit()
            }.recover(owner, frame, this) { now }

        fun openSheet(): Visit.DirectSheet {
            val first = assertNotNull(restore(start))
            assertTrue(first.gain())
            now = 3500
            first.loss()
            assertEquals(Receipt(indexed, saved, 3), receipt)
            now = 0
            val visit = assertNotNull(restore(saved.copy()))
            assertTrue(visit.gain())
            now = 5499
            val sheet = assertNotNull(visit.openReply())
            assertEquals(8999L, receipt.frame.activeMs)
            assertEquals(label, sheet.text)
            val ring = CallMix(cueLoop = "tone", ringHaptic = true)
            assertEquals(listOf(ring, CallMix(), ring), mixes)
            return sheet
        }

        fun checkRetired(sheet: Visit.DirectSheet) {
            assertNull(sheet.text)
            sheet.choose()
            sheet.cancel()
            for (copy in listOf(saved, receipt.frame)) assertNull(restore(copy.copy()))
            assertEquals(2, stops.size)
        }

        val nextKey = indexed.copy(occurrence = indexed.occurrence + 1)
        val nextCall = CallOccurrence(true, "next")

        fun replaceCall() {
            assertTrue(audio.select(nextCall))
            receipt = Receipt(nextKey, start, receipt.revision + 1)
            current = expected.copy(occurrence = nextKey.occurrence)
            now = 0
        }

        fun answerNext(stale: Visit.DirectSheet, elapsed: Long) {
            val first = assertNotNull(restore(start.copy(), nextKey, nextCall))
            val rival = assertNotNull(restore(start.copy(), nextKey, nextCall))
            assertTrue(first.gain())
            assertFalse(rival.gain())
            now = 3500
            first.loss()
            assertEquals(saved, receipt.frame)
            // The projections are identical. Only the selected occurrence distinguishes the questions.
            repeat(2) { assertNull(restore(saved.copy())) }
            val active = assertNotNull(restore(saved.copy(), nextKey, nextCall))
            assertTrue(active.gain())
            val fresh = assertNotNull(active.openReply())
            val before = receipt
            now = elapsed
            stale.choose()
            stale.cancel()
            first.sample(Control.Decline)
            rival.loss()
            assertEquals(before, receipt)
            assertEquals(label, fresh.text)
            assertEquals(CallMix(cueLoop = "next", ringHaptic = true), mixes.last())
            repeat(2) { fresh.choose() }
            assertEquals(Status.Spent, receipt.status)
            assertEquals(elapsed, receipt.frame.activeMs)
            assertEquals(CallMix(), mixes.last())
            repeat(2) { assertNull(restore(saved.copy(), nextKey, nextCall)) }
        }
    }

    @Test fun lostSubmitReplyCannotReplayOrSpendTheNextIdenticalQuestion() = with(Recovery()) {
        val sheet = openSheet()
        afterSubmit = { error("reply lost") }
        assertEquals("reply lost", assertFailsWith<IllegalStateException> { sheet.choose() }.message)
        afterSubmit = {}
        checkRetired(sheet)
        assertEquals(Status.Spent, receipt.status)
        assertTrue(thread("chat-2").isEmpty())
        replaceCall()
        answerNext(sheet, 8999)
        assertEquals(listOf<Pair<Key, Input>>(indexed to Input.Choose("2"), nextKey to Input.Choose("2")), released)
    }

    @Test fun lostSpendReplyCannotReplayAndTheNextQuestionStillTimesOutOnce() = with(Recovery()) {
        val sheet = openSheet()
        acknowledgeSpend = false
        sheet.choose()
        checkRetired(sheet)
        assertEquals(Status.Spent, receipt.status)
        assertTrue(requests.isEmpty())
        replaceCall()
        answerNext(sheet, 9000)
        assertEquals(listOf<Pair<Key, Input>>(nextKey to Input.Timeout), released)
    }

    @Test fun replacingTheQuestionAtTheDeadlineDoesNotSendAnOldTimeoutIntoIt() = with(Recovery()) {
        val sheet = openSheet()
        atSpend = { replaceCall() }
        now++
        sheet.choose()
        assertEquals(nextKey, receipt.key)
        assertEquals(Status.Paused, receipt.status)
        assertTrue(requests.isEmpty())
        answerNext(sheet, 8999)
        assertEquals(listOf<Pair<Key, Input>>(nextKey to Input.Choose("2")), released)
    }

    @Test fun changedMappingInsideSpentWriteCannotReleaseEitherMessage() {
        for (other in mismatches() + null) with(Recovery()) {
            val sheet = openSheet()
            atSpend = { current = other }
            sheet.choose()
            assertEquals(other, current)
            assertEquals(Receipt(indexed, saved.copy(activeMs = 8999), 6, Status.Spent), receipt)
            current = expected
            checkRetired(sheet)
            assertTrue(requests.isEmpty())
            assertEquals(pending.entries, selected.callLog().entries)
        }
    }

    @Test fun stableTerminalMappingReleasesOneOriginalOptionAfterSilence() = with(Recovery()) {
        val sheet = openSheet()
        sheet.choose()
        checkRetired(sheet)
        assertEquals(listOf<Input>(Input.Choose("2")), requests)
        assertEquals(listOf(true, false, true, false), mixes.map { it.ringHaptic })
    }

    @Test fun delayedConfirmationAfterRestartReleasesOnlyTheOriginalTimeout() = with(Recovery()) {
        val sheet = openSheet()
        now += 138
        atSpend = { current = null }
        sheet.choose()
        checkRetired(sheet)
        assertEquals(Receipt(indexed, saved.copy(activeMs = 9000), 6, Status.Spent), receipt)
        assertEquals(listOf<Input>(Input.Timeout), requests)
    }

    @Test fun rejectedSilenceLeavesActiveReceiptAndReplacementRinging() {
        for (tie in listOf(false, true)) with(Recovery()) {
            val sheet = openSheet()
            val active = receipt
            val next = CallOccurrence(true, "next")
            assertTrue(audio.select(next))
            assertTrue(audio.resumeRing(next))
            if (tie) now++
            sheet.choose()
            checkRetired(sheet)
            assertEquals(listOf(true, false), stops)
            assertEquals(Status.Active, active.status)
            assertEquals(active, receipt)
            assertTrue(requests.isEmpty())
            assertEquals(CallMix(cueLoop = "next", ringHaptic = true), mixes.last())
            assertTrue(audio.pause(next))
            assertEquals(CallMix(), mixes.last())
        }
    }
}
