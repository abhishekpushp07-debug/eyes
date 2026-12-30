package studio.apps.calls

import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.*
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.apps.calls.ConnectedReturn.Fence
import studio.apps.calls.ConnectedReturn.Reveal
import studio.apps.calls.ConnectedSelection.Line
import studio.apps.calls.RealInterruptions.*
import studio.apps.calls.screen.Caption
import studio.apps.calls.screen.ConnectedCall
import studio.apps.calls.screen.Control
import studio.apps.calls.screen.Input
import studio.apps.calls.screen.Offer
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector
import studio.engine.session.CallState.Connected
import studio.engine.session.CallState.Ringing
import studio.media.call.*

internal class ConnectedReturnTest private constructor(kind: Kind) : DeathJournal {
    constructor() : this(Kind.Outgoing)

    private val open = Open("q", "c", 41, kind)
    private val key = Key(7, open, null)
    private val caption = Caption(open.id, "s", "  x  ")
    private val line = Line("L2", caption, "voice-2")
    private val path = VoicePath()
    private val mixes = mutableListOf<CallMix>()
    private var onPlay = {}
    private val audio = CallAudio(path) {
        mixes += it
        if (it.line != null) onPlay()
    }
    private val call = CallOccurrence(kind == Kind.Incoming).also { assertTrue(audio.select(it)) }
    private val original = ConnectedSelection(key, call, "bed", line)
    private var live: ConnectedSelection? = original
    private val initial = Save(open, Connected("c", 59800, "s"), line.id, 300)
    private var record = Receipt(key, initial)
    private var now = 400L
    private var claimed = {}
    private var spending = { true }
    private var loseMoveReply = false
    private var beforeMove = {}
    private var afterMove = {}
    private var moves = 0
    private val third = Line("L3", caption.copy(speaker = "t"), "voice-3")

    private var read = {}
    private var stopped: Receipt? = null
    private var onStopCheck = {}
    override fun confirmedStopped(): Receipt? {
        onStopCheck()
        return stopped
    }

    override fun selected(): Receipt {
        read()
        return record
    }
    override fun replace(previous: Receipt, next: Receipt): Boolean {
        if (record != previous) return false
        val moving = next.frame.lineId != previous.frame.lineId
        if (moving) {
            moves++
            beforeMove()
        }
        record = next
        if (next.status == Status.Spent) return spending()
        if (next.status == Status.Active) claimed()
        if (moving) afterMove()
        return !loseMoveReply || !moving
    }

    private fun selector(state: Connected = assertIs<Connected>(record.frame.state)): CallSelector {
        return CallSelector().apply {
            accept(open)
            accept(Answer(open.id))
            accept(Position(open.id, state.elapsedMs, state.speaking))
        }
    }

    private fun writer(source: ConnectedSelection = original, selected: CallSelector = selector()) =
        ConnectedReturn(selected, this, audio, source) { live }

    private fun ConnectedReturn.visit() = assertNotNull(recover(record.frame.copy()) { now })

    private inner class Ring {
        val facts = CallSelector().apply { accept(open) }
        val source = RingSelection(key.copy(offer = Offer.Performed("pick")), call)
        var issued: RingSelection? = source
        var lookup = {}
        val start = Receipt(source.key, Save(open, Ringing("c"), null, 17800))
        val answer = Save(open, Connected("c", 0, "s"), line.id, 0)
        val inputs = mutableListOf<Input>()
        var spent: Receipt? = null

        init {
            live = null
            record = start
        }

        fun recover(
            binding: RingSelection = source, saved: Save = record.frame.copy(), stoppedWriter: Boolean = false,
        ) = binding.recover(facts, this@ConnectedReturnTest, audio, saved, { now }, {
            lookup()
            issued
        }, stoppedWriter) { id, input ->
            assertEquals(open.id, id)
            assertEquals(Status.Spent, record.status)
            assertEquals(CallMix(), mixes.last())
            assertNull(path.current.value)
            spent = record
            inputs += input
            commitLine()
        }

        fun commitLine() {
            issued = null
            // The director publishes a separate committed selection on the same opening and media occurrence.
            facts.accept(Answer(open.id))
            facts.accept(Position(open.id, 0, "s"))
            live = original
            record = Receipt(key, answer, record.revision + 1)
        }
    }

    @Test fun theQueuedRingLossAfterAnAnswerCannotStopTheLineOrSpendItsFirstSecondTwice() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val old = assertNotNull(ring.recover())
            val equal = assertNotNull(ring.recover())
            assertTrue(old.gain())
            now += 175
            val lateLoss = old::loss
            old.sample(Control.Answer)
            assertEquals(ring.start.copy(frame = ring.start.frame.copy(activeMs = 17975),
                revision = 2, status = Status.Spent), ring.spent)
            assertEquals(Receipt(key, ring.answer, 3), record)
            val connected = writer(selected = ring.facts)
            val fresh = connected.visit()
            val copy = writer(selected = ring.facts).visit()
            now += 90000
            assertTrue(fresh.gain())
            assertFalse(copy.gain())
            val voice = assertNotNull(path.current.value)
            now += 999
            lateLoss()
            old.sample(Control.Answer)
            assertFalse(old.gain())
            assertFalse(equal.gain())
            assertEquals(Receipt(key, ring.answer, 4, Status.Active), record)
            fresh.sample()
            assertEquals(ConnectedCall("c", "0:00", "s", listOf(caption)), connected.screen(fresh))
            now++
            fresh.sample()
            assertEquals("0:01", connected.screen(fresh)?.time)
            assertEquals(Save(open, Connected("c", 1000, "s"), line.id, 1000), record.frame)
            assertEquals(listOf<Input>(Input.CallAnswer("pick")), ring.inputs)
            assertSame(voice, path.current.value)
            assertEquals(listOf(CallMix("ring", true), CallMix(),
                CallMix(blip = "connect", voiceBed = "bed", line = "voice-2")), mixes)
        }
    }

    @Test fun aRecordingBetweenSpentAndFirstGainHoldsTheLineUntilFreshFocus() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val old = assertNotNull(ring.recover())
            val twin = assertNotNull(ring.recover())
            assertTrue(old.gain())
            now += 175
            old.sample(Control.Answer)
            assertEquals(Status.Spent, ring.spent?.status)
            assertEquals(17975L, ring.spent?.frame?.activeMs)
            val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
            assertTrue(path.acquire(recording))
            val denied = writer(selected = ring.facts)
            val busy = denied.visit()
            val delayed = writer(selected = ring.facts).visit()
            assertFalse(busy.gain())
            val paused = Receipt(key, ring.answer, 5)
            assertEquals(paused, record)
            assertNull(denied.screen(busy))
            now += 90000
            old.loss()
            old.sample(Control.Answer)
            assertFalse(old.gain())
            assertFalse(twin.gain())
            busy.loss()
            busy.sample()
            assertFalse(busy.gain())
            assertNull(audio.listenRing(call))
            assertSame(recording, path.current.value)
            val silent = listOf(CallMix("ring", true), CallMix())
            assertEquals(silent, mixes)
            assertEquals(paused, record)
            path.release(recording)
            assertNull(path.current.value)
            assertFalse(busy.gain())
            assertEquals(silent, mixes)
            val connected = writer(selected = ring.facts)
            val fresh = connected.visit()
            val copy = writer(selected = ring.facts).visit()
            assertTrue(fresh.gain())
            val grant = assertNotNull(path.current.value)
            assertEquals(VoiceOwner.Kind.CALL, grant.kind)
            assertFalse(delayed.gain())
            assertFalse(copy.gain())
            assertFalse(old.gain())
            busy.loss()
            old.loss()
            assertEquals(Receipt(key, ring.answer, 6, Status.Active), record)
            assertSame(grant, path.current.value)
            now += 999
            fresh.sample()
            assertEquals(ConnectedCall("c", "0:00", "s", listOf(caption)), connected.screen(fresh))
            now++
            fresh.sample()
            assertEquals("0:01", connected.screen(fresh)?.time)
            assertEquals(Save(open, Connected("c", 1000, "s"), line.id, 1000), record.frame)
            assertEquals(listOf<Input>(Input.CallAnswer("pick")), ring.inputs)
            assertEquals(silent + CallMix(blip = "connect", voiceBed = "bed", line = "voice-2"), mixes)
            fresh.loss()
            assertTrue(audio.end(call))
            assertFalse(audio.end(call))
            assertNull(path.current.value)
        }
    }

    @Test fun theSpentRingCannotRestartBeforeEitherConnectedCopyAsksForFocus() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val visit = assertNotNull(ring.recover())
            assertTrue(visit.gain())
            read = { if (record.status == Status.Spent) assertNull(audio.listenRing(call)) }
            visit.sample(Control.Answer)
            val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
            assertTrue(path.acquire(recording))
            assertNull(audio.listenRing(call))
            assertFalse(audio.resumeRing(call))
            assertEquals(Receipt(key, ring.answer, 3), record)
            assertSame(recording, path.current.value)
            assertEquals(listOf(CallMix("ring", true), CallMix()), mixes)
            assertEquals(listOf<Input>(Input.CallAnswer("pick")), ring.inputs)
        }
    }

    @Test fun losingTheSpentReplyCannotReviveTheRingOrDisplaceARecordingDuringTheWrite() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val first = assertNotNull(ring.recover())
            val copy = assertNotNull(ring.recover())
            assertTrue(first.gain())
            val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
            spending = {
                assertEquals(Status.Spent, record.status)
                assertTrue(path.acquire(recording))
                assertNull(audio.listenRing(call))
                false
            }
            first.sample(Control.Answer)
            assertEquals(ring.start.copy(revision = 2, status = Status.Spent), record)
            assertTrue(ring.inputs.isEmpty())
            assertNull(ring.recover())
            first.loss()
            assertFalse(copy.gain())
            assertSame(recording, path.current.value)
            path.release(recording)
            assertFalse(audio.resumeRing(call))
            assertEquals(listOf(CallMix("ring", true), CallMix()), mixes)
        }
    }

    @Test fun bothCopiesStaySilentAfterRecordingReleaseUntilTheDirectorCommitsTheAnswer() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val first = assertNotNull(ring.recover())
            val copy = assertNotNull(ring.recover())
            assertTrue(first.gain())
            now += 175
            val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
            spending = {
                assertTrue(path.acquire(recording))
                false
            }
            first.sample(Control.Answer)
            val terminal = ring.start.copy(frame = ring.start.frame.copy(activeMs = 17975),
                revision = 2, status = Status.Spent)
            assertEquals(terminal, record)
            path.release(recording)
            now += 90000
            for (stale in listOf(copy, first)) {
                assertFalse(stale.gain())
                stale.sample(Control.Answer)
                stale.loss()
                assertNull(ring.recover(saved = ring.start.frame.copy()))
                assertNull(audio.listenRing(call))
                assertNull(audio.listen(call, "bed", "voice-2"))
            }
            assertNull(path.current.value)
            assertEquals(terminal, record)
            assertEquals(Ringing("c"), ring.facts.call)
            val silent = listOf(CallMix("ring", true), CallMix())
            assertEquals(silent, mixes)
            val next = VoiceOwner(VoiceOwner.Kind.RECORDING)
            assertTrue(path.acquire(next))
            first.loss()
            copy.loss()
            assertSame(next, path.current.value)
            path.release(next)

            // Neither an equal screen nor the committed line alone can replace the terminal receipt.
            val connected = selector(assertIs<Connected>(ring.answer.state))
            assertNull(writer(selected = connected).recover(ring.answer.copy()) { now })
            live = original
            assertNull(writer(selected = connected).recover(ring.answer.copy()) { now })
            ring.commitLine()
            live = null
            assertNull(writer(selected = ring.facts).recover(ring.answer.copy()) { now })
            live = original
            val fresh = writer(selected = ring.facts)
            val focus = fresh.visit()
            val rival = writer(selected = ring.facts).visit()
            assertEquals(silent, mixes)
            assertTrue(focus.gain())
            assertFalse(rival.gain())
            assertEquals(Receipt(key, ring.answer, 4, Status.Active), record)
            now += 250
            focus.loss()
            val grant = assertNotNull(path.current.value)
            now += 90000
            val replacement = writer(selected = ring.facts)
            val restored = replacement.visit()
            assertTrue(restored.gain())
            first.loss()
            copy.loss()
            focus.loss()
            now += 750
            restored.sample()
            assertEquals("0:01", replacement.screen(restored)?.time)
            assertEquals(1000L, record.frame.activeMs)
            assertSame(grant, path.current.value)
            assertTrue(ring.inputs.isEmpty())
            val lineMix = CallMix(blip = "connect", voiceBed = "bed", line = "voice-2")
            assertEquals(silent + listOf(lineMix, CallMix(), lineMix.copy(blip = null)), mixes)
        }
    }

    @Test fun withdrawalOnFirstReservationAfterLostSpentNeedsANewDirectorDecision() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val first = assertNotNull(ring.recover())
            val twin = assertNotNull(ring.recover())
            assertTrue(first.gain())
            now += 175
            val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
            spending = {
                assertTrue(path.acquire(recording))
                false
            }
            first.sample(Control.Answer)
            assertEquals(ring.start.copy(frame = ring.start.frame.copy(activeMs = 17975),
                revision = 2, status = Status.Spent), record)
            path.release(recording)
            now += 90000
            ring.commitLine()
            val prior = writer(selected = ring.facts)
            val attempt = prior.visit()
            val delayed = writer(selected = ring.facts).visit()
            val silent = listOf(CallMix("ring", true), CallMix())
            val replacement = VoiceOwner(VoiceOwner.Kind.RECORDING)
            runBlocking {
                // Observe the actual StateFlow publication on the writer thread, before acquire returns.
                val watch = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
                    val grant = path.current.filterNotNull().first()
                    assertEquals(VoiceOwner.Kind.CALL, grant.kind)
                    assertEquals(Receipt(key, ring.answer, 4, Status.Active), record)
                    assertEquals(silent, mixes)
                    live = null
                    path.current.first { it == null }
                    assertTrue(path.acquire(replacement))
                }
                assertFalse(attempt.gain())
                assertEquals(silent, mixes)
                assertTrue(watch.isCompleted)
            }
            assertEquals(Receipt(key, ring.answer, 5), record)
            assertNull(prior.screen(attempt))
            for (stale in listOf(first, twin, attempt, delayed)) {
                stale.loss()
                assertFalse(stale.gain())
                stale.sample(Control.Answer)
            }
            assertTrue(audio.select(null))
            assertSame(replacement, path.current.value)
            path.release(replacement)
            now += 90000
            assertFalse(audio.select(call))
            assertNull(writer(selected = ring.facts).recover(ring.answer.copy()) { now })
            assertNull(path.current.value)
            assertEquals(silent, mixes)

            val fresh = original.copy(key = key.copy(occurrence = 8), call = CallOccurrence(true))
            live = fresh
            assertTrue(audio.select(fresh.call))
            val next = writer(fresh, ring.facts)
            assertNull(next.recover(ring.answer.copy()) { now })
            record = Receipt(fresh.key, ring.answer)
            val restored = next.visit()
            val copy = writer(fresh, ring.facts).visit()
            assertTrue(restored.gain())
            assertFalse(copy.gain())
            val voice = assertNotNull(path.current.value)
            attempt.loss()
            delayed.loss()
            assertFalse(first.gain())
            now += 1000
            restored.sample()
            assertSame(voice, path.current.value)
            assertEquals(1000L, record.frame.activeMs)
            assertEquals(ConnectedCall("c", "0:01", "s", listOf(caption)), next.screen(restored))
            assertEquals(silent + CallMix(blip = "connect", voiceBed = "bed", line = "voice-2"), mixes)
            assertTrue(ring.inputs.isEmpty())
        }
    }

    @Test fun restoringApprovalAfterAWithdrawnReservationCannotSpendThePausedReceiptAgain() {
        ConnectedReturnTest(Kind.Incoming).run {
            val first = writer().visit()
            runBlocking {
                val watch = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
                    path.current.filterNotNull().first()
                    live = null
                }
                assertFalse(first.gain())
                assertTrue(watch.isCompleted)
            }
            val paused = Receipt(key, initial, 2)
            assertEquals(paused, record)
            live = original
            now += 90000
            val retry = writer().visit()
            assertFalse(retry.gain())
            assertEquals(paused, record)
            assertNull(path.current.value)
            assertTrue(mixes.isEmpty())

            val fresh = original.copy(key = key.copy(occurrence = 8), call = CallOccurrence(true))
            live = fresh
            assertTrue(audio.select(fresh.call))
            record = Receipt(fresh.key, initial)
            val next = writer(fresh)
            val visit = next.visit()
            assertTrue(visit.gain())
            val held = assertNotNull(path.current.value)
            first.loss()
            retry.loss()
            assertSame(held, path.current.value)
            assertEquals(listOf(caption), next.screen(visit)?.rows)
            assertEquals("connect", mixes.single().blip)
        }
    }

    @Test fun aNewActiveReceiptDuringReservationCannotBeOverwrittenByTheRejectedWriter() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val answer = assertNotNull(ring.recover())
            assertTrue(answer.gain())
            answer.sample(Control.Answer)
            val visit = writer(selected = ring.facts).visit()
            val newer = Receipt(key, ring.answer, 5, Status.Active)
            read = { if (path.current.value != null) record = newer }
            assertFalse(visit.gain())
            visit.loss()
            assertEquals(newer, record)
            assertNull(path.current.value)
            assertEquals(listOf<Input>(Input.CallAnswer("pick")), ring.inputs)
            assertEquals(listOf(CallMix("ring", true), CallMix()), mixes)
        }
    }

    @Test fun aLateSpentReplyAfterMediaDismissalCannotAuthorizeTheAnswerOrDisplaceARecording() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val first = assertNotNull(ring.recover())
            val twin = assertNotNull(ring.recover())
            assertTrue(first.gain())
            now += 175
            val other = VoiceOwner(VoiceOwner.Kind.RECORDING)
            spending = {
                assertTrue(audio.ringRetired(call))
                assertTrue(audio.select(null))
                assertTrue(path.acquire(other))
                now += 90000
                true // Storage reports success after dismissal, while the director still returns the old key.
            }
            first.sample(Control.Answer)
            assertEquals(ring.start.copy(frame = ring.start.frame.copy(activeMs = 17975),
                revision = 2, status = Status.Spent), record)
            assertSame(ring.source, ring.issued)
            for (stale in listOf(first, twin)) {
                assertFalse(stale.gain())
                stale.sample(Control.Answer)
                stale.loss()
            }
            assertNull(ring.recover())
            assertFalse(audio.select(call))
            assertSame(other, path.current.value)
            assertTrue(ring.inputs.isEmpty())
            assertEquals(listOf(CallMix("ring", true), CallMix()), mixes)
        }
    }

    @Test fun anEqualNewDirectorSelectionCannotBeClaimedByTheDisplacedWriter() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val answer = assertNotNull(ring.recover())
            assertTrue(answer.gain())
            answer.sample(Control.Answer)
            val delayed = writer(selected = ring.facts).visit()
            val replacement = original.copy()
            live = replacement
            val fresh = writer(replacement, ring.facts).visit()
            assertFalse(delayed.gain())
            assertEquals(Receipt(key, ring.answer, 3), record)
            assertNull(path.current.value)
            assertTrue(fresh.gain())
            delayed.loss()
            assertEquals("voice-2", mixes.last().line)
            assertEquals(1, mixes.count { it.blip == "connect" })
        }
    }

    @Test fun aNewActiveRevisionWithAnIdenticalLineCannotAuthorizeTheOldClaim() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val answer = assertNotNull(ring.recover())
            assertTrue(answer.gain())
            answer.sample(Control.Answer)
            val visit = writer(selected = ring.facts).visit()
            var reads = 0
            read = {
                if (record.status == Status.Active && ++reads == 2) record = record.copy(revision = 5)
            }
            assertFalse(visit.gain())
            assertEquals(Receipt(key, ring.answer, 5, Status.Active), record)
            assertNull(path.current.value)
            assertEquals(listOf(CallMix("ring", true), CallMix()), mixes)
        }
    }

    @Test fun aThrownSpentReplyLeavesNoActionToRepeatAndCancellationStillPropagates() {
        for (failure in listOf(IOException(), CancellationException())) {
            ConnectedReturnTest(Kind.Incoming).run {
                val ring = Ring()
                val visit = assertNotNull(ring.recover())
                assertTrue(visit.gain())
                spending = { throw failure }
                if (failure is CancellationException) {
                    assertSame(failure, assertFailsWith<CancellationException> { visit.sample(Control.Answer) })
                } else visit.sample(Control.Answer)
                assertEquals(Status.Spent, record.status)
                assertTrue(audio.ringRetired(call))
                visit.sample(Control.Answer)
                visit.loss()
                assertFalse(visit.gain())
                assertNull(ring.recover())
                assertTrue(ring.inputs.isEmpty())
                assertEquals(listOf(CallMix("ring", true), CallMix()), mixes)
            }
        }
    }

    @Test fun aFencedRingWriterStillHoldingALossCannotSilenceTheReplacementAfterItAnswers() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val old = assertNotNull(ring.recover())
            assertTrue(old.gain())
            now += 175
            old.sample()
            val delayed = old::loss
            assertTrue(audio.pause(call)) // Independent supervisor. The old writer still has its own listener.
            stopped = record
            val resumed = assertNotNull(ring.recover(stoppedWriter = true))
            val other = assertNotNull(ring.recover(stoppedWriter = true))
            now += 90000
            assertTrue(resumed.gain())
            assertFalse(other.gain())
            now += 24
            resumed.sample(Control.Answer)
            assertEquals(17999L, ring.spent?.frame?.activeMs)
            val connected = writer(selected = ring.facts)
            val fresh = connected.visit()
            assertTrue(fresh.gain())
            val grant = assertNotNull(path.current.value)
            val active = record
            now += 40
            delayed()
            old.sample(Control.Answer)
            resumed.loss()
            assertFalse(old.gain())
            assertEquals(active, record)
            assertSame(grant, path.current.value)
            assertEquals(listOf<Input>(Input.CallAnswer("pick")), ring.inputs)
            val cue = CallMix("ring", true)
            assertEquals(listOf(cue, CallMix(), cue, CallMix(),
                CallMix(blip = "connect", voiceBed = "bed", line = "voice-2")), mixes)
            fresh.sample()
            assertEquals(40L, record.frame.activeMs)
            assertEquals(listOf(caption), connected.screen(fresh)?.rows)
            fresh.loss()
            assertEquals(Status.Paused, record.status)
            assertTrue(audio.end(call))
            assertFalse(audio.end(call))
            assertNull(path.current.value)
        }
    }

    @Test fun anAnswerAtTheDeadlineFallsBackOnceAndCannotChargeTheConnectedClock() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val old = assertNotNull(ring.recover())
            assertTrue(old.gain())
            now += 200
            old.sample(Control.Answer)
            assertEquals(18000L, ring.spent?.frame?.activeMs)
            val connected = writer(selected = ring.facts)
            val fresh = connected.visit()
            assertTrue(fresh.gain())
            old.loss()
            old.sample(Control.Answer)
            assertEquals(listOf<Input>(Input.PerformFallback), ring.inputs)
            assertEquals(ring.answer, record.frame)
            assertEquals(listOf(caption), connected.screen(fresh)?.rows)
            assertEquals(1, mixes.count { it.blip == "connect" })
        }
    }

    @Test fun equalRingSavesCannotSupplyMissingAuthorityOrAnOutgoingReservation() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val copy = ring.start.frame.copy()
            ring.issued = null
            assertNull(ring.recover(saved = copy))
            ring.issued = ring.source.copy(key = ring.source.key.copy(occurrence = 8))
            assertNull(ring.recover(saved = copy))
            ring.issued = ring.source
            val pending = assertNotNull(ring.recover(saved = copy))
            val wrong = ring.source.copy(call = CallOccurrence(false))
            assertTrue(audio.select(wrong.call))
            assertFalse(pending.gain())
            ring.issued = wrong
            assertNull(ring.recover(wrong, copy))
            assertEquals(ring.start, record)
            assertTrue(ring.inputs.isEmpty())
            assertTrue(mixes.none { it.cueLoop != null })
            assertNull(path.current.value)
        }
    }

    @Test fun theStoppedRingClaimChecksTheCertificateThenTheDirectorThenTheMediaSelection() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val old = assertNotNull(ring.recover())
            assertTrue(old.gain())
            assertTrue(audio.pause(call))
            val active = record
            stopped = active
            val rejected = assertNotNull(ring.recover(stoppedWriter = true))
            stopped = active.copy(revision = 2)
            assertFalse(rejected.gain())
            stopped = active
            val stale = assertNotNull(ring.recover(stoppedWriter = true))
            onStopCheck = { ring.issued = null }
            assertFalse(stale.gain())
            onStopCheck = {}
            ring.issued = ring.source
            val lost = assertNotNull(ring.recover(stoppedWriter = true))
            val next = CallOccurrence(true)
            ring.lookup = { assertTrue(audio.select(next)) }
            assertFalse(lost.gain())
            old.loss()
            assertTrue(audio.canListenRing(next, true))
            assertEquals(1, mixes.count { it.ringHaptic })
            assertEquals(active, record)
            assertTrue(ring.inputs.isEmpty())
        }
    }

    @Test fun withdrawingTheRingDuringItsSpentReadCannotReleaseAnAnswerOrAReplay() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val old = assertNotNull(ring.recover())
            assertTrue(old.gain())
            read = { if (record.status == Status.Spent) ring.issued = null }
            now += 100
            old.sample(Control.Answer)
            assertEquals(Status.Spent, record.status)
            read = {}
            ring.issued = ring.source
            assertNull(ring.recover())
            assertTrue(ring.inputs.isEmpty())
            assertEquals(Ringing("c"), ring.facts.call)
            assertEquals(listOf(CallMix("ring", true), CallMix()), mixes)
            assertNull(path.current.value)
        }
    }

    @Test fun interruptedLineReturnsFromOneCopyWithoutRepeatingTheConnectCueOrCountingDowntime() {
        val first = writer()
        val old = first.visit()
        assertTrue(old.gain())
        val mix = CallMix(blip = "connect", voiceBed = "bed", line = "voice-2")
        assertEquals(mix, mixes.single())
        val voice = assertNotNull(path.current.value)
        now += 150
        old.loss()
        assertEquals(initial.copy(state = Connected("c", 59950, "s"), activeMs = 450), record.frame)
        assertEquals(CallMix(), mixes.last())
        assertNull(first.screen(old))
        assertFalse(path.acquire(VoiceOwner(VoiceOwner.Kind.NOTE)))
        now += 90000
        val next = writer()
        assertNull(next.recover(initial.copy()) { now })
        val resumed = next.visit()
        val rival = writer().visit()
        assertTrue(resumed.gain())
        assertFalse(rival.gain())
        old.loss()
        old.sample()
        assertSame(voice, path.current.value)
        assertEquals(listOf(mix, CallMix(), mix.copy(blip = null)), mixes)
        assertTrue(mixes.last().duckBed)
        assertEquals(ConnectedCall("c", "0:59", "s", listOf(caption)), next.screen(resumed))
        now += 50
        resumed.sample()
        assertEquals("1:00", next.screen(resumed)?.time)
        resumed.loss()
        assertEquals(500L, record.frame.activeMs)
        assertEquals(Connected("c", 60000, "s"), record.frame.state)
        assertEquals(line.id, record.frame.lineId)
        assertEquals(CallMix(), mixes.last())
    }

    @Test fun identicalLineAtTheSameTickRetiresTheOldListenerBeforeReplayingTheClip() {
        val first = writer()
        val old = first.visit()
        assertTrue(old.gain())
        val voice = assertNotNull(path.current.value)
        val start = mixes.single()
        val next = assertNotNull(first.advance(old) {
            assertNull(first.screen(old))
            assertEquals(listOf(start, CallMix()), mixes)
            assertEquals(Receipt(key, initial, 2), record)
            assertSame(voice, path.current.value)
            assertFalse(path.acquire(VoiceOwner(VoiceOwner.Kind.RECORDING)))
            live = original.copy(line = line.copy(id = "L3"))
        })
        assertEquals(Receipt(key, initial.copy(lineId = "L3"), 3), record)
        assertNull(writer().recover(initial.copy()) { now })
        val fresh = next.visit()
        assertTrue(fresh.gain())
        val active = record
        now += 200
        assertNull(first.advance(old) { fail() })
        assertFalse(old.gain())
        old.sample()
        old.loss()
        assertNull(first.screen(old))
        assertEquals(active, record)
        assertEquals(listOf(start, CallMix(), start.copy(blip = null)), mixes)
        assertSame(voice, path.current.value)
        fresh.sample()
        assertEquals(ConnectedCall("c", "1:00", "s", listOf(caption)), next.screen(fresh))
        assertEquals(Save(open, Connected("c", 60000, "s"), "L3", 500), record.frame)
    }

    @Test fun aTickInTheLastDirectorReadCannotAuthorizeTheEarlierScreen() {
        ConnectedReturnTest(Kind.Incoming).run {
            var reads = 0
            lateinit var visit: Visit
            val first = ConnectedReturn(selector(), this, audio, original) {
                if (reads > 0 && --reads == 0) {
                    now++
                    visit.sample()
                }
                live
            }
            visit = first.visit()
            assertTrue(visit.gain())
            val held = assertNotNull(path.current.value)
            reads = 5 // The last director check after both visit checks.
            assertNull(first.screen(visit))
            assertEquals(0, reads)
            assertEquals(2L, record.revision)
            assertEquals(301L, record.frame.activeMs)
            assertNotNull(first.screen(visit))
            val current = assertNotNull(first.speechReceipt(visit, held))
            assertEquals(record, current)
            assertNull(first.speechReceipt(visit, VoiceOwner(VoiceOwner.Kind.CALL)))
            assertSame(held, path.current.value)
            assertEquals("connect", mixes.single().blip)
            now++
            visit.sample()
            val latest = assertNotNull(first.speechReceipt(visit, held))
            assertEquals(current.revision + 1, latest.revision)
            assertEquals(record, latest)
            visit.loss()
            assertNull(first.speechReceipt(visit, held))
            val second = writer()
            val fresh = second.visit()
            assertTrue(fresh.gain())
            assertSame(held, path.current.value)
            assertNull(first.speechReceipt(visit, held))
            assertNull(second.speechReceipt(visit, held))
            assertNull(first.speechReceipt(fresh, held))
            assertEquals(record, second.speechReceipt(fresh, held))
        }
    }

    @Test fun aDelayedStopAfterTwoIncomingTicksCannotUseThePreviousSpeaker() {
        ConnectedReturnTest(Kind.Incoming).run {
            val ring = Ring()
            val answer = assertNotNull(ring.recover())
            assertTrue(answer.gain())
            answer.sample(Control.Answer)
            val writer = writer(selected = ring.facts)
            val visit = writer.visit()
            assertTrue(visit.gain())
            val grant = assertNotNull(path.current.value)
            val admitted = assertNotNull(writer.speechReceipt(visit, grant))
            val cuts = mutableListOf<Receipt>()
            fun stop(request: Receipt) {
                if (writer.speechReceipt(visit, grant) == request) cuts += request
            }
            stop(admitted) // The cut request was sent. No confirmation of silence has arrived.
            now++
            visit.sample()
            val middle = assertNotNull(writer.speechReceipt(visit, grant))
            now += 999
            visit.sample()
            val latest = assertNotNull(writer.speechReceipt(visit, grant))
            assertEquals(listOf(4L, 5L, 6L), listOf(admitted, middle, latest).map { it.revision })
            assertEquals(1000L, latest.frame.activeMs)
            assertEquals("0:01", writer.screen(visit)?.time)
            stop(admitted)
            stop(middle)
            var reads = 0
            read = { if (++reads == 4) ring.facts.accept(Position(open.id, 1000, "t")) }
            stop(latest)
            assertEquals(4, reads)
            assertEquals(listOf(admitted), cuts)
            assertNull(writer.speechReceipt(visit, grant))
            assertNull(writer.screen(visit))
            assertEquals(latest, record)
            assertEquals(listOf<Input>(Input.CallAnswer("pick")), ring.inputs)
            assertEquals(listOf(null, null, "voice-2"), mixes.map { it.line })
            assertSame(grant, path.current.value)
        }
    }

    @Test fun aDelayedDrainCannotCreditTheOldSpeakerOrStopARenewedListener() {
        ConnectedReturnTest(Kind.Incoming).run {
            val facts = selector()
            val first = writer(selected = facts)
            val old = first.visit()
            assertTrue(old.gain())
            val grant = assertNotNull(path.current.value)
            val admitted = assertNotNull(first.speechReceipt(old, grant))
            now++
            old.sample()
            val middle = assertNotNull(first.speechReceipt(old, grant))
            now += 199
            old.sample()
            val latest = assertNotNull(first.speechReceipt(old, grant))
            assertEquals(500L, latest.frame.activeMs)
            var reads = 0
            read = { if (++reads == 4) facts.accept(Position(open.id, 60000, "t")) }
            assertNull(first.screen(old))
            assertEquals(4, reads)
            assertEquals(latest, record)
            // The director independently confirms the original speaker before the focus change.
            facts.accept(Position(open.id, 60000, "s"))
            old.loss()
            val second = writer(selected = facts)
            val fresh = second.visit()
            assertTrue(fresh.gain())
            val renewed = assertNotNull(second.speechReceipt(fresh, grant))
            assertEquals(latest.copy(revision = 5), renewed)
            for (stale in listOf(admitted, middle, latest)) {
                assertNull(first.speechReceipt(old, grant))
                assertNotEquals(stale, second.speechReceipt(fresh, grant))
            }
            old.loss()
            assertEquals(renewed, record)
            assertSame(grant, path.current.value)
            assertEquals("1:00", second.screen(fresh)?.time)
            assertEquals(1, mixes.count { it.blip == "connect" })
            assertEquals(listOf("voice-2", null, "voice-2"), mixes.map { it.line })
            fresh.loss()
            assertSame(grant, path.current.value)
            assertTrue(audio.end(call))
            assertNull(path.current.value)
        }
    }

    @Test fun aSpeakerChangeDuringFinalReservationConfirmationCannotStartTheOldLine() {
        ConnectedReturnTest(Kind.Incoming).run {
            val facts = selector()
            val first = writer(selected = facts)
            val visit = first.visit()
            var reads = 0
            read = {
                if (path.current.value != null && ++reads == 2) facts.accept(Position(open.id, 59800, "t"))
            }
            assertFalse(visit.gain())
            assertEquals(2, reads)
            assertTrue(mixes.none { it.line != null || it.blip != null })
            assertNull(path.current.value)
            assertEquals(Receipt(key, initial, 2), record)
        }
    }

    @Test fun aRenewalDuringTheFinalPauseLookupCannotRevealOverTheNewReceipt() {
        ConnectedReturnTest(Kind.Incoming).run {
            val facts = selector()
            var reads = 0
            val first = ConnectedReturn(facts, this, audio, original) {
                if (record == Receipt(key, initial, 2) && ++reads == 2) {
                    val renewed = writer(selected = facts).visit()
                    assertTrue(renewed.gain())
                    renewed.loss()
                }
                live
            }
            val old = first.visit()
            assertTrue(old.gain())
            val grant = assertNotNull(path.current.value)
            assertNull(first.advance(old) { fail("superseded pause must not reveal") })
            assertEquals(Receipt(key, initial, 4), record)
            assertEquals(0, moves)
            assertTrue(audio.canListen(call))
            val fresh = writer(selected = facts).visit()
            assertTrue(fresh.gain())
            old.loss()
            assertFalse(old.gain())
            assertEquals(firstActive.copy(revision = 5), record)
            assertEquals(1, mixes.count { it.blip == "connect" })
            assertSame(grant, path.current.value)
        }
    }

    @Test fun aSupersededMoveCannotPublishTheSpeakerDuringTheFinalDirectorLookup() {
        ConnectedReturnTest(Kind.Incoming).run {
            val facts = selector()
            var reads = 0
            val first = ConnectedReturn(facts, this, audio, original) {
                if (record.revision == 3L && ++reads == 2) record = record.copy(revision = 4)
                live
            }
            val old = first.visit()
            assertTrue(old.gain())
            val held = assertNotNull(path.current.value)
            assertNull(first.advance(old) { live = original.copy(line = third) })
            assertEquals(4L, record.revision)
            assertEquals(1, moves)
            assertEquals(initial.state, facts.call)
            assertNull(first.reconcile())
            assertEquals(listOf("voice-2", null), mixes.map { it.line })
            assertSame(held, path.current.value)
        }
    }

    @Test fun finalIntervalIsCountedOnceAcrossANewSpeakerAndFocusGap() {
        val first = writer()
        val old = first.visit()
        assertTrue(old.gain())
        now += 175
        val row = Line("L3", caption.copy(speaker = "t"), "voice-3")
        val next = assertNotNull(first.advance(old) { live = original.copy(line = row) })
        val frame = Save(open, Connected("c", 59975, "t"), "L3", 475)
        assertEquals(frame, record.frame)
        now += 90000
        val fresh = next.visit()
        assertTrue(fresh.gain())
        assertEquals("voice-3", mixes.last().line)
        assertEquals(listOf(row.caption), next.screen(fresh)?.rows)
        now += 25
        fresh.loss()
        assertEquals(frame.copy(state = Connected("c", 60000, "t"), activeMs = 500), record.frame)
    }

    @Test fun lostMoveReplyReconcilesOnceOnTheRetainedSelectorWithoutReplayingRevealOrConnect() {
        val selected = selector()
        val first = writer(selected = selected)
        val old = first.visit()
        assertTrue(old.gain())
        val voice = assertNotNull(path.current.value)
        now += 175
        loseMoveReply = true
        assertNull(first.advance(old) { live = original.copy(line = third) })
        val moved = Save(open, Connected("c", 59975, "t"), "L3", 475)
        assertEquals(Receipt(key, moved, 3), record)
        assertEquals(Connected("c", 59975, "s"), selected.call)
        assertNull(writer(selected = selected).reconcile())
        assertNull(writer(assertNotNull(live), selected).recover(moved) { now })
        assertNull(first.advance(old) { fail() })
        now += 90000
        val next = assertNotNull(first.reconcile())
        assertNull(first.reconcile())
        assertEquals(moved.state, selected.call)
        assertEquals(Receipt(key, moved, 3), record)
        assertEquals(CallMix(), mixes.last())
        assertNull(next.recover(initial) { now })
        val fresh = next.visit()
        assertTrue(fresh.gain())
        assertFalse(old.gain())
        old.loss()
        old.sample()
        assertEquals(listOf("connect", null, null), mixes.map { it.blip })
        assertEquals(listOf("voice-2", null, "voice-3"), mixes.map { it.line })
        assertSame(voice, path.current.value)
        now += 25
        fresh.sample()
        assertEquals(ConnectedCall("c", "1:00", "t", listOf(third.caption)), next.screen(fresh))
        assertEquals(500L, record.frame.activeMs)
    }

    @Test fun sameTickIdenticalSpeakerCannotReenterReconciliationThroughTheJournal() {
        val first = writer()
        val old = first.visit()
        assertTrue(old.gain())
        val grant = assertNotNull(path.current.value)
        loseMoveReply = true
        assertNull(first.advance(old) { live = original.copy(line = line.copy(id = "L3")) })
        var reads = 0
        read = {
            reads++
            read = {}
            assertNull(first.reconcile())
        }
        val next = assertNotNull(first.reconcile())
        assertEquals(1, reads)
        assertNull(first.reconcile())
        assertNull(next.recover(initial.copy()) { now })
        assertTrue(next.visit().gain())
        assertSame(grant, path.current.value)
        assertEquals(listOf("voice-2", null, "voice-2"), mixes.map { it.line })
    }

    @Test fun missingDirectorOrRivalReceiptsCannotRepairTheSelectorFromEitherCopy() {
        val selected = selector()
        val first = writer(selected = selected)
        val old = first.visit()
        assertTrue(old.gain())
        loseMoveReply = true
        val next = original.copy(line = third)
        assertNull(first.advance(old) { live = next })
        val moved = record
        for (replacement in listOf(null, original, next.copy(call = CallOccurrence(false)),
            next.copy(line = third.copy(voice = "other")),
            next.copy(line = third.copy(caption = third.caption.copy(words = "x"))))) {
            live = replacement
            assertNull(first.reconcile())
            assertEquals(initial.state, selected.call)
            assertEquals(moved, record)
        }
        live = next
        for (rival in listOf(moved.copy(revision = 4), moved.copy(status = Status.Active),
            moved.copy(status = Status.Spent), moved.copy(key = key.copy(occurrence = 8)),
            moved.copy(frame = initial), moved.copy(frame = moved.frame.copy(activeMs = 301)))) {
            record = rival
            assertNull(first.reconcile())
            assertEquals(initial.state, selected.call)
            assertEquals(rival, record)
        }
        record = moved
        selected.accept(Position(open.id, 59801, "s"))
        assertNull(first.reconcile())
        assertEquals(Connected("c", 59801, "s"), selected.call)
        assertEquals(CallMix(), mixes.last())
    }

    @Test fun thrownWriteCanOnlyPublishWhatWasActuallyStored() {
        val selected = selector()
        val first = writer(selected = selected)
        val old = first.visit()
        assertTrue(old.gain())
        beforeMove = { throw IOException() }
        assertNull(first.advance(old) { live = target })
        assertEquals(Receipt(key, initial, 2), record)
        assertNull(first.reconcile())
        assertNull(first.advance(old) { fail() })
        assertEquals(initial.state, selected.call)
        assertEquals(CallMix(), mixes.last())

        // The director abandons the failed move and authorizes a different revealed line.
        live = original
        beforeMove = {}
        val second = writer(selected = selected)
        val visit = second.visit()
        assertTrue(visit.gain())
        afterMove = {
            assertNull(second.reconcile())
            throw IOException()
        }
        assertNull(second.advance(visit) { live = target.copy(line = third.copy(id = "L4")) })
        assertNull(first.reconcile())
        assertEquals(initial.state, selected.call)
        val repaired = assertNotNull(second.reconcile())
        assertNull(second.reconcile())
        assertTrue(repaired.visit().gain())
        assertEquals("L4", record.frame.lineId)
        assertEquals("voice-3", mixes.last().line)
        assertEquals(2, moves)
    }

    private val previous = Connected("c", 59975, "s")
    private val pause = Receipt(key, Save(open, previous, "L2", 475), 2)
    private val target = original.copy(line = third)

    private fun loseWriter(): Reveal {
        val first = writer()
        val old = first.visit()
        assertTrue(old.gain())
        val grant = assertNotNull(path.current.value)
        now += 175
        var retained: Reveal? = null
        afterMove = { throw IOException() }
        assertNull(first.advance(old) {
            assertEquals(pause, record)
            assertEquals(CallMix(), mixes.last())
            retained = Reveal(pause, original, target, grant)
            live = target
        })
        afterMove = {}
        assertEquals(Receipt(key, Save(open, Connected("c", 59975, "t"), "L3", 475), 3), record)
        return assertNotNull(retained) // No writer, visit or selector crosses this boundary.
    }

    @Test fun freshWriterNeedsTheFencedRevealOnceThenCanAdvanceTheNextLine() {
        val reveal = loseWriter()
        val grant = assertNotNull(path.current.value)
        val fence = Fence(pause, call, audio, path, assertNotNull(path.current.value))
        val selected = selector(previous)
        val fresh = writer(selected = selected)
        val saved = record.frame.copy()
        assertNull(fresh.reconcile())
        assertNull(writer(target, selected).recover(saved) { now })
        now += 90000
        read = {
            read = {}
            assertNull(reveal.resume(writer(selected = selector(previous)), fence))
        }
        val repair = assertNotNull(reveal.resume(fresh, fence))
        assertNull(reveal.resume(writer(selected = selector(previous)), fence))
        assertEquals(1, moves)
        assertEquals(Receipt(key, saved, 3), record)
        assertEquals(CallMix(), mixes.last())
        val resumed = repair.visit()
        val rival = writer(target, selected).visit()
        assertTrue(resumed.gain())
        assertFalse(rival.gain())
        assertEquals(listOf(third.caption), repair.screen(resumed)?.rows)
        now += 25
        val fourth = assertNotNull(repair.advance(resumed) { live = original.copy(line = line.copy(id = "L4")) })
        val visit = fourth.visit()
        assertTrue(visit.gain())
        assertEquals(ConnectedCall("c", "1:00", "s", listOf(caption)), fourth.screen(visit))
        assertEquals(Save(open, Connected("c", 60000, "s"), "L4", 500), record.frame)
        assertEquals(2, moves)
        assertSame(grant, path.current.value)
        assertEquals(listOf("voice-2", null, "voice-3", null, "voice-2"), mixes.map { it.line })
        assertEquals(1, mixes.count { it.blip == "connect" })
    }

    @Test fun equalCopyOfPriorIncomingSelectionCannotSpendTheRetainedReveal() {
        ConnectedReturnTest(Kind.Incoming).run {
            val reveal = loseWriter()
            val grant = assertNotNull(path.current.value)
            val fence = Fence(pause, call, audio, path, grant)
            val selected = selector(previous)
            val moved = record
            val silent = mixes.toList()
            val copy = original.copy()
            assertEquals(original, copy)
            assertNotSame(original, copy)
            now += 90000
            read = { fail("a copy must not enter the retained reveal") }
            assertNull(reveal.resume(writer(copy, selected), fence))
            read = {}
            assertEquals(previous, selected.call)
            assertSame(moved, record)
            assertEquals(silent, mixes)
            assertSame(grant, path.current.value)

            val repaired = assertNotNull(reveal.resume(writer(original, selected), fence))
            assertNull(reveal.resume(writer(original, selector(previous)), fence))
            assertEquals(silent, mixes)
            val visit = repaired.visit()
            assertTrue(visit.gain())
            now += 25
            visit.sample()
            assertEquals(ConnectedCall("c", "1:00", "t", listOf(third.caption)), repaired.screen(visit))
            assertEquals(500L, record.frame.activeMs)
            assertEquals(1, moves)
            assertSame(grant, path.current.value)
            assertEquals(listOf("voice-2", null, "voice-3"), mixes.map { it.line })
            assertEquals(1, mixes.count { it.blip == "connect" })
        }
    }

    @Test fun staleDirectorOrAudioEvidenceAndWithdrawalDuringReadCannotRepairADeadWriter() {
        val reveal = loseWriter()
        val fence = Fence(pause, call, audio, path, assertNotNull(path.current.value))
        val selected = selector(previous)
        val fresh = writer(selected = selected)
        val moved = record
        for (bad in listOf(null, fence.copy(paused = moved), fence.copy(paused = pause.copy(revision = 4)),
            fence.copy(call = CallOccurrence(false)), fence.copy(audio = CallAudio(path) {}),
            fence.copy(path = VoicePath()), fence.copy(grant = VoiceOwner(VoiceOwner.Kind.CALL)))) {
            assertNull(reveal.resume(fresh, bad))
        }
        read = {
            read = {}
            live = target.copy(line = third.copy(voice = "other"))
        }
        assertNull(reveal.resume(fresh, fence))
        live = target
        record = moved.copy(revision = 5)
        assertNull(reveal.resume(fresh, fence))
        record = moved
        val other = VoiceOwner(VoiceOwner.Kind.CALL)
        read = {
            read = {}
            path.release(assertNotNull(path.current.value))
            assertTrue(path.acquire(other))
        }
        assertNull(reveal.resume(fresh, fence))
        assertSame(other, path.current.value)
        assertEquals(previous, selected.call)
        assertEquals(moved, record)
        assertEquals(1, moves)
        assertEquals(CallMix(), mixes.last())
    }

    @Test fun changedDirectorInsideRecoveryCannotPrepareAVisit() {
        val stale = writer()
        read = { live = target }
        assertNull(stale.recover(initial.copy()) { now })
        assertEquals(Receipt(key, initial), record)
        assertTrue(mixes.isEmpty())
    }

    @Test fun changedDirectorInsideGainCannotStartTheFirstMix() {
        val visit = writer().visit()
        var claims = 0
        read = {
            // The first active read confirms the claim. The second selects the mix.
            if (record.status == Status.Active && ++claims == 2) live = target
        }
        assertFalse(visit.gain())
        assertEquals(2, claims)
        assertTrue(mixes.isEmpty())
        assertNull(path.current.value)
        assertEquals(Receipt(key, initial, 2), record)
    }

    @Test fun changedDirectorInTheLastScreenReadCannotRenderTheOldLine() {
        val first = writer()
        val visit = first.visit()
        assertTrue(visit.gain())
        var reads = 0
        read = { if (++reads == 3) live = target }
        assertNull(first.screen(visit))
        assertEquals(3, reads)
        visit.loss()
        assertEquals(CallMix(), mixes.last())
    }

    @Test fun changedDirectorInTheLastPauseReadCannotRevealOrMoveTheOldLine() {
        val first = writer()
        val visit = first.visit()
        assertTrue(visit.gain())
        now += 175
        var reads = 0
        read = { if (record == pause && ++reads == 2) live = target }
        assertNull(first.advance(visit) { fail("withdrawn director selection") })
        assertEquals(2, reads)
        assertEquals(0, moves)
        assertEquals(pause, record)
        assertEquals(CallMix(), mixes.last())
    }

    @Test fun aDifferentHostsLiveGrantCannotConfirmTheIncomingReveal() {
        ConnectedReturnTest(Kind.Incoming).run {
            loseWriter()
            val selected = selector(previous)
            val elsewhere = VoicePath()
            val other = CallAudio(elsewhere) {}
            val another = CallOccurrence(true)
            assertTrue(other.select(another))
            assertTrue(other.resumeConnected(another, "bed", "voice-2"))
            assertTrue(other.pause(another))
            val grant = assertNotNull(elsewhere.current.value)
            val mismatched = Reveal(pause, original, target, grant)
            val fence = Fence(pause, call, audio, elsewhere, grant)
            assertNull(mismatched.resume(writer(selected = selected), fence))
            assertEquals(previous, selected.call)
            assertSame(grant, elsewhere.current.value)
            assertEquals(CallMix(), mixes.last())
        }
    }

    @Test fun anIncomingWriteReplyCannotPublishAfterLosingItsReservationDuringLookup() {
        ConnectedReturnTest(Kind.Incoming).run {
            val selected = selector()
            val first = writer(selected = selected)
            val visit = first.visit()
            assertTrue(visit.gain())
            val grant = assertNotNull(path.current.value)
            now += 175
            loseMoveReply = true
            assertNull(first.advance(visit) { live = target })
            val moved = record
            read = {
                read = {}
                path.release(grant)
            }
            assertNull(first.reconcile())
            assertNull(path.current.value)
            val rival = VoiceOwner(VoiceOwner.Kind.CALL)
            assertTrue(path.acquire(rival))
            assertNull(first.reconcile())
            assertEquals(previous, selected.call)
            assertSame(rival, path.current.value)
            assertEquals(moved, record)
            assertEquals(1, moves)
            assertEquals(CallMix(), mixes.last())
        }
    }

    @Test fun incomingReservationLostAtThePauseCannotRevealOrWriteTheNextSpeaker() {
        ConnectedReturnTest(Kind.Incoming).run {
            val selected = selector()
            val first = writer(selected = selected)
            val visit = first.visit()
            assertTrue(visit.gain())
            val grant = assertNotNull(path.current.value)
            now += 175
            read = { if (record == pause) path.release(grant) }
            assertNull(first.advance(visit) { fail("lost reservation") })
            assertEquals(previous, selected.call)
            assertEquals(pause, record)
            assertNull(path.current.value)
            assertEquals(0, moves)
            assertEquals(CallMix(), mixes.last())
        }
    }

    @Test fun lostIncomingWriterAndReservationNeedANewDirectorAndMediaOccurrence() {
        ConnectedReturnTest(Kind.Incoming).run {
            val reveal = loseWriter()
            val grant = assertNotNull(path.current.value)
            val fence = Fence(pause, call, audio, path, grant)
            val stale = selector(previous)
            val old = writer(selected = stale)
            val moved = record
            assertTrue(audio.select(null))
            val silent = mixes.toList()
            assertNull(path.current.value)
            now += 90000
            assertFalse(path.acquire(grant))
            assertFalse(audio.select(call))
            assertNull(reveal.resume(old, fence))
            assertNull(writer(target, stale).recover(moved.frame.copy()) { now })
            assertEquals(previous, stale.call)
            assertEquals(moved, record)
            assertEquals(silent, mixes)

            // The director independently authorizes a new occurrence despite equal display saves.
            val fresh = target.copy(key = key.copy(occurrence = 8), call = CallOccurrence(true))
            live = fresh
            assertTrue(audio.select(fresh.call))
            val selected = selector(Connected("c", 59975, "t"))
            assertNull(writer(fresh, selected).recover(moved.frame.copy()) { now })
            record = Receipt(fresh.key, moved.frame.copy())
            assertNull(writer(target, selected).recover(moved.frame.copy()) { now })
            val next = writer(fresh, selected)
            val visit = next.visit()
            val copy = writer(fresh, selected).visit()
            assertTrue(visit.gain())
            assertFalse(copy.gain())
            val voice = assertNotNull(path.current.value)
            assertNotSame(grant, voice)
            val active = record
            assertNull(reveal.resume(old, fence))
            assertNull(reveal.resume(old, fence.copy(grant = voice)))
            assertFalse(audio.pause(call))
            assertFalse(audio.end(call))
            assertEquals(active, record)
            assertEquals(previous, stale.call)
            assertSame(voice, path.current.value)
            assertEquals(silent + CallMix(blip = "connect", voiceBed = "bed", line = "voice-3"), mixes)
            now += 25
            visit.sample()
            assertEquals(ConnectedCall("c", "1:00", "t", listOf(third.caption)), next.screen(visit))
            assertEquals(500L, record.frame.activeMs)
            assertEquals(1, moves)
        }
    }

    @Test fun missingRepeatedOrUnrelatedRevealLeavesTheOldLineSilent() {
        for (replacement in listOf(null, original, original.copy(line = null),
            original.copy(line = line.copy(id = "")), original.copy(line = line.copy(id = "L3", voice = "")),
            original.copy(key = key.copy(occurrence = 8), line = line.copy(id = "L3")),
            original.copy(call = CallOccurrence(false), line = line.copy(id = "L3")))) {
            live = original
            val first = writer()
            val old = first.visit()
            assertTrue(old.gain())
            assertNull(first.advance(old) { live = replacement })
            assertEquals(initial, record.frame)
            assertEquals(Status.Paused, record.status)
            assertEquals(CallMix(), mixes.last())
            assertFalse(old.gain())
        }
    }

    @Test fun competingReceiptDuringRevealSurvivesAllCallbacksFromTheOldLine() {
        val first = writer()
        val old = first.visit()
        assertTrue(old.gain())
        val replacement = Receipt(key.copy(occurrence = 8), initial)
        assertNull(first.advance(old) {
            live = original.copy(line = line.copy(id = "L3"))
            record = replacement
        })
        assertNull(first.advance(old) { fail() })
        old.sample()
        old.loss()
        assertEquals(replacement, record)
        assertEquals(CallMix(), mixes.last())
    }

    @Test fun absentOrChangedBindingOnGainHoldsTheSavedLineInSilence() {
        for (replacement in listOf(null, original.copy(line = null), original.copy(key = key.copy(occurrence = 8)),
            original.copy(line = line.copy(id = "L1")), original.copy(line = line.copy(voice = "other")),
            original.copy(line = line.copy(caption = caption.copy(words = "x"))))) {
            live = original
            val next = writer()
            val pending = next.visit()
            claimed = { live = replacement }
            assertFalse(pending.gain())
            assertNull(next.screen(pending))
            assertEquals(initial, record.frame)
            assertEquals(Status.Paused, record.status)
            assertTrue(mixes.isEmpty())
            assertNull(path.current.value)
        }
    }

    @Test fun unresolvableSavedLineCannotBecomeAnEmptyCallOrBorrowAnotherSpeaker() {
        val invalid = listOf(null, line.copy(id = "L1"), line.copy(caption = caption.copy(occurrence = "other")),
            line.copy(caption = caption.copy(speaker = "other")), line.copy(caption = caption.copy(words = " ")),
            line.copy(voice = ""))
        for (bad in invalid) {
            val changed = original.copy(line = bad)
            live = changed
            assertNull(writer(changed).recover(initial.copy()) { now })
        }
        assertTrue(mixes.isEmpty())
        assertEquals(Receipt(key, initial), record)
    }

    @Test fun replacementDuringOutputSilencesTheOldLineAndLeavesTheNewReceiptIntact() {
        val next = writer()
        val visit = next.visit()
        val replacement = Receipt(key.copy(occurrence = 8), initial, 2)
        onPlay = { record = replacement }
        assertFalse(visit.gain())
        assertNull(next.screen(visit))
        assertEquals(replacement, record)
        assertEquals(2, mixes.size)
        assertEquals(CallMix(), mixes.last())
        val other = CallOccurrence(true, "other")
        assertTrue(audio.select(other))
        assertTrue(audio.resumeRing(other))
        visit.loss()
        assertFalse(visit.gain())
        assertEquals(CallMix(cueLoop = "other", ringHaptic = true), mixes.last())
    }

    @Test fun explicitlyUnvoicedCaptionsAndAnEmptyConnectedCallUseOnlyTheBed() {
        for (row in listOf(line.copy(voice = null), null)) {
            val selection = original.copy(line = row)
            live = selection
            val frame = initial.copy(state = Connected("c", 59800, row?.caption?.speaker), lineId = row?.id)
            record = Receipt(key, frame, record.revision + 1)
            val next = writer(selection)
            val active = next.visit()
            assertTrue(active.gain())
            assertEquals("bed", mixes.last().voiceBed)
            assertFalse(mixes.last().duckBed)
            assertEquals(listOfNotNull(row?.caption), next.screen(active)?.rows)
            active.loss()
        }
    }

    @Test fun aDelayedIncomingGainCannotSpendTheNewBindingsIdenticalPausedRevision() {
        ConnectedReturnTest(Kind.Incoming).run {
            val old = writer().visit()
            val changed = original.copy(line = line.copy(voice = "new-take"))
            live = changed
            val next = writer(changed)
            val fresh = next.visit()
            assertFalse(old.gain())
            assertEquals(Receipt(key, initial), record)
            assertTrue(mixes.isEmpty())
            assertTrue(fresh.gain())
            old.loss()
            assertEquals("new-take", mixes.single().line)
            assertEquals(listOf(caption), next.screen(fresh)?.rows)
            assertEquals(Receipt(key, initial, 1, Status.Active), record)
        }
    }

    @Test fun withdrawalOnTheLastIncomingGainReadStopsTheMixAndHoldsTheClaim() {
        ConnectedReturnTest(Kind.Incoming).run {
            val source = writer()
            val visit = source.visit()
            var reads = 0
            // Target the last read after playback starts, independent of preflight checks.
            onPlay = { read = { if (record.status == Status.Active && ++reads == 2) live = null } }
            assertFalse(visit.gain())
            assertEquals(2, reads)
            assertNull(source.screen(visit))
            assertEquals(listOf("voice-2", null), mixes.map { it.line })
            assertEquals(Receipt(key, initial, 1, Status.Active), record)
            live = original
            assertNull(writer().recover(initial.copy()) { now })
        }
    }

    @Test fun withdrawalDuringAnIncomingActiveWriteCannotContinuePlayingOrChargeMoreTime() {
        ConnectedReturnTest(Kind.Incoming).run {
            val source = writer()
            val visit = source.visit()
            assertTrue(visit.gain())
            now += 175
            claimed = { live = null }
            visit.sample()
            assertEquals(CallMix(), mixes.last())
            assertNull(source.screen(visit))
            now += 90000
            live = original
            visit.loss()
            assertFalse(visit.gain())
            assertEquals(pause.copy(status = Status.Active), record)
            assertNull(writer().recover(record.frame.copy()) { now })
        }
    }

    private val firstActive = Receipt(key, initial, 1, Status.Active)

    private fun stoppedIncoming(): Visit {
        val old = writer().visit()
        assertTrue(old.gain())
        assertEquals(firstActive, record)
        assertTrue(audio.pause(call))
        stopped = firstActive
        return old
    }

    private fun ConnectedReturn.restart() = assertNotNull(recoverAfterDeath(record.frame.copy()) { now })

    @Test fun aNewListenerAtTheClaimKeepsThePausedOrStoppedRevisionAndTheSameGrant() {
        for (dead in listOf(false, true)) ConnectedReturnTest(Kind.Incoming).run {
            val old = if (dead) stoppedIncoming() else writer().visit().also {
                assertTrue(it.gain())
                it.loss()
            }
            val held = assertNotNull(path.current.value)
            val checkpoint = record
            var replacing = false
            lateinit var current: CallAudio.Listener
            val waiting = ConnectedReturn(selector(), this, audio, original) {
                if (replacing) {
                    replacing = false
                    current = assertNotNull(audio.listen(call, "bed", "voice-2"))
                }
                live
            }
            val stale = if (dead) waiting.restart() else waiting.visit()
            now += 90000
            replacing = true
            assertFalse(stale.gain())
            old.loss()
            stale.loss()
            assertNull(waiting.screen(stale))
            assertEquals(checkpoint, record)
            assertTrue(audio.listening(call, current))
            assertSame(held, path.current.value)
            assertEquals(listOf("voice-2", null, "voice-2"), mixes.map { it.line })
            assertTrue(audio.pause(call, current))
            val fresh = writer()
            val visit = if (dead) fresh.restart() else fresh.visit()
            assertTrue(visit.gain())
            assertEquals(checkpoint.copy(revision = checkpoint.revision + 1, status = Status.Active), record)
            assertEquals(listOf(caption), fresh.screen(visit)?.rows)
            assertEquals(1, mixes.count { it.blip == "connect" })
        }
    }

    @Test fun aReplacementStartingAndPausingOnTheSameTickCannotAuthorizeTheInterruptedGain() {
        ConnectedReturnTest(Kind.Incoming).run {
            val first = writer().visit()
            assertTrue(first.gain())
            first.loss()
            val held = assertNotNull(path.current.value)
            val claim = firstActive.copy(revision = 3)
            var reads = 0
            lateinit var middle: Visit
            val interrupted = ConnectedReturn(selector(), this, audio, original) {
                if (record == claim && ++reads == 2) {
                    stopped = claim
                    middle = writer().restart()
                    assertTrue(middle.gain())
                    middle.loss()
                    stopped = null
                }
                live
            }
            val stale = interrupted.visit()
            assertFalse(stale.gain())
            assertEquals(Receipt(key, initial, 5), record)
            assertEquals(listOf("voice-2", null, "voice-2", null), mixes.map { it.line })
            assertNull(interrupted.screen(stale))
            assertSame(held, path.current.value)
            now += 90000
            val next = writer()
            val fresh = next.visit()
            assertTrue(fresh.gain())
            for (old in listOf(first, stale, middle)) {
                old.loss()
                old.sample()
                assertFalse(old.gain())
            }
            assertEquals(firstActive.copy(revision = 6), record)
            assertEquals(listOf(caption), next.screen(fresh)?.rows)
            assertSame(held, path.current.value)
            assertEquals(1, mixes.count { it.blip == "connect" })
            assertEquals(3, mixes.count { it.line != null })
            now += 200
            fresh.sample()
            assertEquals("1:00", next.screen(fresh)?.time)
            assertEquals(500L, record.frame.activeMs)
        }
    }

    @Test fun aChangedActiveRevisionInsideTheDirectorReadCannotQueueTheIdenticalLine() {
        val first = writer().visit()
        assertTrue(first.gain())
        first.loss()
        val held = assertNotNull(path.current.value)
        val claim = firstActive.copy(revision = 3)
        var directorReads = 0
        val stale = ConnectedReturn(selector(), this, audio, original) {
            if (record == claim && ++directorReads == 2) record = claim.copy(revision = 4)
            live
        }.visit()
        assertFalse(stale.gain())
        assertEquals(claim.copy(revision = 4), record)
        assertSame(held, path.current.value)
        assertTrue(audio.canListen(call))
        assertEquals(listOf("voice-2", null), mixes.map { it.line })
    }

    @Test fun aReplacementDuringRevealCannotSpendTheSilentCheckpointOrChangeSpeaker() {
        val facts = selector()
        val first = writer(selected = facts)
        val old = first.visit()
        assertTrue(old.gain())
        val held = assertNotNull(path.current.value)
        lateinit var current: CallAudio.Listener
        now += 175
        assertNull(first.advance(old) {
            current = assertNotNull(audio.listen(call, "bed", "voice-2"))
            live = target
        })
        assertEquals(0, moves)
        assertEquals(pause, record)
        assertEquals(previous, facts.call)
        old.loss()
        assertTrue(audio.listening(call, current))
        assertSame(held, path.current.value)
        assertEquals(listOf("voice-2", null, "voice-2"), mixes.map { it.line })
    }

    @Test fun aHeldGrantDuringReconciliationCannotCertifyTheReplacementIsSilent() {
        val facts = selector()
        val first = writer(selected = facts)
        val old = first.visit()
        assertTrue(old.gain())
        val held = assertNotNull(path.current.value)
        now += 175
        loseMoveReply = true
        assertNull(first.advance(old) { live = target })
        val moved = record
        lateinit var current: CallAudio.Listener
        read = {
            read = {}
            current = assertNotNull(audio.listen(call, "bed", "voice-2"))
        }
        assertNull(first.reconcile())
        assertEquals(previous, facts.call)
        assertTrue(audio.listening(call, current))
        assertSame(held, path.current.value)
        assertTrue(audio.pause(call, current))
        val fresh = assertNotNull(first.reconcile())
        assertNull(first.reconcile())
        assertEquals(moved, record)
        assertEquals(1, moves)
        assertTrue(fresh.visit().gain())
        assertEquals("voice-3", mixes.last().line)
        assertEquals(1, mixes.count { it.blip == "connect" })
    }

    @Test fun delayedIncomingLossAndGainCannotSilenceAnotherWriterOfTheSameLineAndTick() {
        ConnectedReturnTest(Kind.Incoming).run {
            val old = stoppedIncoming()
            val voice = assertNotNull(path.current.value)
            val next = writer()
            val fresh = next.restart()
            val competing = writer().restart()
            now += 90000
            assertTrue(fresh.gain())
            assertFalse(competing.gain())
            old.loss()
            assertFalse(old.gain())
            old.sample()
            assertNull(next.screen(old))
            assertEquals(firstActive.copy(revision = 2), record)
            val start = CallMix(blip = "connect", voiceBed = "bed", line = "voice-2")
            assertEquals(listOf(start, CallMix(), start.copy(blip = null)), mixes)
            assertSame(voice, path.current.value)
            now += 200
            fresh.sample()
            assertEquals(ConnectedCall("c", "1:00", "s", listOf(caption)), next.screen(fresh))
            assertEquals(Receipt(key, Save(open, Connected("c", 60000, "s"), "L2", 500), 3, Status.Active), record)
            assertEquals(0, moves)
        }
    }

    @Test fun theReplacementLosingItsBindingDuringTheLastWriteNeedsItsOwnStoppedRevision() {
        ConnectedReturnTest(Kind.Incoming).run {
            val old = stoppedIncoming()
            val next = writer()
            val fresh = next.restart()
            assertTrue(fresh.gain())
            val grant = assertNotNull(path.current.value)
            now += 175
            claimed = { live = null }
            fresh.sample()
            claimed = {}
            val final = pause.copy(revision = 3, status = Status.Active)
            assertEquals(final, record)
            assertNull(next.screen(fresh))
            assertEquals(CallMix(), mixes.last())
            now += 90000
            live = original
            assertNull(writer().recover(final.frame.copy()) { now })
            for (bad in listOf(null, firstActive, final.copy(revision = 2), final.copy(status = Status.Paused),
                final.copy(key = key.copy(occurrence = 8)), final.copy(frame = initial))) {
                stopped = bad
                assertNull(writer().recoverAfterDeath(final.frame.copy()) { now })
            }
            assertEquals(final, record)
            stopped = final
            val resumed = writer()
            val active = resumed.restart()
            assertTrue(active.gain())
            old.loss()
            fresh.loss()
            assertFalse(old.gain())
            assertFalse(fresh.gain())
            assertEquals(final.copy(revision = 4), record)
            assertSame(grant, path.current.value)
            assertEquals(listOf("voice-2", null, "voice-2", null, "voice-2"), mixes.map { it.line })
            assertEquals(1, mixes.count { it.blip == "connect" })
            now += 25
            active.sample()
            assertEquals(ConnectedCall("c", "1:00", "s", listOf(caption)), resumed.screen(active))
            assertEquals(500L, record.frame.activeMs)
        }
    }

    @Test fun stoppedEvidenceAndDirectorAreCheckedAgainAtTheIncomingClaim() {
        ConnectedReturnTest(Kind.Incoming).run {
            val old = stoppedIncoming()
            val losing = writer().restart()
            stopped = null
            assertFalse(losing.gain())
            assertEquals(firstActive, record)
            stopped = firstActive
            val delayed = writer().restart()
            onStopCheck = {
                onStopCheck = {}
                old.loss()
                live = original.copy(line = line.copy(voice = "changed"))
            }
            assertFalse(delayed.gain())
            assertEquals(firstActive, record)
            assertEquals(listOf("voice-2", null), mixes.map { it.line })
            live = original
            assertTrue(writer().restart().gain())
            assertEquals(firstActive.copy(revision = 2), record)
        }
    }

    @Test fun aReservationLostDuringTheIncomingDirectorCheckCannotSpendTheStoppedRevision() {
        ConnectedReturnTest(Kind.Incoming).run {
            stoppedIncoming()
            val grant = assertNotNull(path.current.value)
            val other = VoiceOwner(VoiceOwner.Kind.RECORDING)
            var withdraw = false
            val next = ConnectedReturn(selector(), this, audio, original) {
                if (withdraw) {
                    withdraw = false
                    path.release(grant)
                    assertTrue(path.acquire(other))
                }
                live
            }
            val fresh = next.restart()
            withdraw = true
            assertFalse(fresh.gain())
            assertSame(other, path.current.value)
            assertEquals(firstActive, record)
            assertEquals(listOf("voice-2", null), mixes.map { it.line })
            assertNull(next.screen(fresh))
        }
    }
}
