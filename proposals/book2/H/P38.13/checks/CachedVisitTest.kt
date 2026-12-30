package studio.apps.calls

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.*
import org.junit.Test
import studio.apps.calls.RealInterruptions.*
import studio.apps.calls.screen.Caption
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector
import studio.engine.session.CallState.Connected
import studio.kernel.AssetId
import studio.media.FakeLineClips
import studio.media.audio.SpokenLinePlayer
import studio.media.audio.SpokenResult
import studio.media.call.*
import studio.script.model.ir.SpokenMarks

class CachedVisitTest {
    @Test fun aTickInvalidatesTheCapturedReceiptWhileTheSameVisitKeepsListening() {
        cachedStart(replaceListener = false)
    }

    @Test fun aNewListenerCanStartAndPauseOnTheSameTickBeforeTheCachedLineQueues() {
        cachedStart(replaceListener = true)
    }

    internal class Call {
        val open = Open("q", "c", 41, Kind.Outgoing)
        val key = Key(7, open, null)
        val call = CallOccurrence(false)
        val line = ConnectedSelection.Line("L3", Caption(open.id, "s", "x"), "clip")
        var selected = ConnectedSelection(key, call, "bed", line)
        var record = Receipt(key, Save(open, Connected("c", 59800, "s"), line.id, 300))
        var rejectTick = false
        var loseMoveReply = false
        val journal = object : Journal {
            override fun selected() = record
            override fun replace(previous: Receipt, next: Receipt): Boolean {
                if (rejectTick || record != previous) return false
                record = next
                return !loseMoveReply || next.frame.lineId == previous.frame.lineId
            }
        }
        val selector = CallSelector().apply {
            accept(open)
            accept(Answer(open.id))
            accept(Position(open.id, 59800, "s"))
        }
        var now = 400L
        val path = VoicePath()
        val mixes = mutableListOf<CallMix>()
        val audio = CallAudio(path) { mixes += it }
        init { assertTrue(audio.select(call)) }
        fun writer() = ConnectedReturn(selector, journal, audio, selected) { selected }
        fun gain(owner: ConnectedReturn) = checkNotNull(owner.recover(record.frame.copy()) { now }).also {
            assertTrue(it.gain())
        }
        val first = writer()
        val old = gain(first)
        val grant = checkNotNull(path.current.value)
        val clips = FakeLineClips()
        val player = SpokenLinePlayer(clips, path)
        val marks = SpokenMarks(AssetId("clip"), List(5) { it * 100 })
        val results = mutableListOf<SpokenResult>()

        fun start(index: Int, owner: ConnectedReturn, visit: Visit, expected: Receipt, afterRead: () -> Unit = {}) {
            play(index) {
                val live = owner.speechReceipt(visit, grant) == expected
                afterRead()
                live
            }
        }

        fun play(index: Int, listening: () -> Boolean) {
            val work = suspend { player.speakCall(marks, index, grant, listening) }
            work.startCoroutine(Continuation(EmptyCoroutineContext) { results += it.getOrThrow() })
        }

        fun next() = checkNotNull(first.advance(old) { selected = selected.copy(line = line.copy(id = "L4")) })
    }

    @Test fun retiringTheGrantDuringFinalConfirmationPreservesTheNewOwner() = with(Call()) {
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        val active = record
        start(2, first, old, active) {
            if (clips.plays == 1 && clips.listener == null) {
                old.loss()
                assertTrue(audio.end(call))
                assertTrue(path.acquire(recording))
            }
        }
        clips.drain(true)
        assertEquals(listOf(SpokenResult.Cut), results)
        assertEquals(active.copy(revision = 2, status = Status.Paused), record)
        assertEquals(0f, player.fraction.floatValue, 0f)
        assertSame(recording, path.current.value)
    }

    @Test fun aRevokedRecordingGrantCannotCompleteTheCachedLineForItsReplacement() = with(Call()) {
        start(2, first, old, record)
        clips.drain(true)
        old.loss()
        assertTrue(audio.end(call))
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        val replacement = VoiceOwner(VoiceOwner.Kind.NOTE)
        assertTrue(path.acquire(recording))
        clips.onQueued = {
            clips.onQueued = {}
            path.release(recording)
            assertTrue(path.acquire(replacement))
        }
        fun request(owner: VoiceOwner) {
            val work = suspend { player.speak(marks, 3, owner) }
            work.startCoroutine(Continuation(EmptyCoroutineContext) { results += it.getOrThrow() })
        }
        request(recording)
        val late = checkNotNull(clips.listener)
        assertEquals(1, clips.cuts)
        assertEquals(30, clips.cutMs)
        request(replacement)
        assertEquals(listOf(SpokenResult.Played, SpokenResult.Shown), results)
        clips.drain(true)
        assertEquals(SpokenResult.Cut, results.last())
        assertEquals(0f, player.fraction.floatValue, 0f)
        request(replacement)
        late(true)
        player.cut(recording)
        assertSame(replacement, path.current.value)
        assertEquals(1, clips.cuts)
        assertEquals(1, clips.opens)
        assertEquals(3, clips.plays)
        clips.drain(true)
        assertEquals(listOf(SpokenResult.Played, SpokenResult.Shown, SpokenResult.Cut, SpokenResult.Played), results)
        assertSame(replacement, path.current.value)
        path.release(replacement)
        assertNull(path.current.value)
    }

    @Test fun listenerRenewedOnTheSameTickBeforeStopReturnsOwnsTheNextLine() = renewDuringStop(false)

    @Test fun aLostStopReplyKeepsTheRenewedListenerWaitingForSilence() = renewDuringStop(true)

    private fun renewDuringStop(loseReply: Boolean) = with(Call()) {
        val active = record
        start(2, first, old, active)
        val late = checkNotNull(clips.listener)
        clips.positionMs = 225
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        lateinit var second: ConnectedReturn
        lateinit var fresh: Visit
        clips.loseCutReply = loseReply
        clips.onCut = {
            clips.drain(true) // Silent, but the player must defer its completion until cut returns.
            second = next()
            fresh = gain(second)
            assertTrue(results.isEmpty())
            assertEquals(0.25f, player.fraction.floatValue, 0f)
            assertSame(grant, path.current.value)
        }
        player.cut(grant)
        val renewed = active.copy(frame = active.frame.copy(lineId = "L4"), revision = 4)
        assertEquals(renewed, second.speechReceipt(fresh, grant))
        if (loseReply) {
            assertTrue(results.isEmpty())
            assertEquals(0.25f, player.fraction.floatValue, 0f)
            player.cut(grant)
            start(3, second, fresh, renewed)
            assertEquals(listOf(SpokenResult.Shown), results)
            assertEquals(1, clips.plays)
            assertEquals(1, clips.cuts)
            assertNull(clips.listener)
            late(true) // Only this post-return confirmation establishes silence.
        }
        val prior = if (loseReply) listOf(SpokenResult.Shown) else emptyList()
        assertEquals(prior + SpokenResult.Cut, results)
        assertEquals(0f, player.fraction.floatValue, 0f)
        assertEquals(renewed, record)
        start(2, first, old, active)
        assertEquals(SpokenResult.Shown, results.last())
        start(3, second, fresh, renewed)
        val current = checkNotNull(clips.listener)
        old.loss()
        assertFalse(old.gain())
        late(true)
        late(false)
        assertSame(current, clips.listener)
        assertEquals(renewed, record)
        assertNotNull(second.screen(fresh))
        assertEquals(300L, clips.positionMs)
        assertEquals(400, clips.endMs)
        assertEquals(30, clips.cutMs)
        assertEquals(1, clips.cuts)
        assertEquals(1, clips.opens)
        assertEquals(2, clips.plays)
        assertEquals(1, mixes.count { it.blip == "connect" })
        clips.drain(true)
        assertEquals(prior + listOf(SpokenResult.Cut, SpokenResult.Shown, SpokenResult.Played), results)
        assertTrue(audio.holdsVoice(call, grant))
        fresh.loss()
        assertTrue(audio.end(call))
        assertNull(path.current.value)
    }

    @Test fun aLateNaturalDrainFollowsTwoConfirmedTicksOnTheContinuingVisit() {
        lateDrain(finished = true, loseFocus = false)
    }

    @Test fun twoConfirmedTicksDoNotTurnAnInterruptedDrainIntoANaturalFinish() {
        lateDrain(finished = false, loseFocus = false)
    }

    @Test fun losingFocusAfterTwoConfirmedTicksRetiresALateNaturalDrain() {
        lateDrain(finished = true, loseFocus = true)
    }

    private fun lateDrain(finished: Boolean, loseFocus: Boolean) = with(Call()) {
        val admitted = checkNotNull(first.speechReceipt(old, grant))
        var expected = admitted
        play(2) { first.speechReceipt(old, grant) == expected }
        val confirm = checkNotNull(clips.listener)
        clips.positionMs = 225
        assertEquals(0.25f, player.fraction.floatValue, 0f)

        fun stop(receipt: Receipt): Boolean {
            if (first.speechReceipt(old, grant) != receipt) return false
            player.cut(grant)
            return true
        }

        clips.loseCutReply = true
        clips.onCut = { clips.drain(!finished) } // Only a new confirmation can settle this line.
        assertTrue(stop(admitted))
        clips.onCut = { fail("duplicate stop") }

        fun tick(elapsed: Long): Receipt {
            now += elapsed
            old.sample()
            expected = checkNotNull(first.speechReceipt(old, grant))
            return expected
        }

        val middle = tick(1)
        assertEquals(2L, middle.revision)
        val last = tick(199)
        assertEquals(3L, last.revision)
        assertEquals(500L, last.frame.activeMs)
        assertEquals("1:00", first.screen(old)?.time)
        assertFalse(stop(admitted))
        assertFalse(stop(middle))
        assertTrue(stop(last)) // Retrying the current request cannot send another cut.
        if (loseFocus) {
            old.loss()
            assertNull(first.speechReceipt(old, grant))
            assertEquals(last.copy(revision = 4, status = Status.Paused), record)
        }
        assertTrue(results.isEmpty())
        assertSame(grant, path.current.value)
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        confirm(finished)
        val played = finished && !loseFocus
        assertEquals(listOf(if (played) SpokenResult.Played else SpokenResult.Cut), results)
        assertEquals(if (played) 1f else 0f, player.fraction.floatValue, 0f)
        assertTrue(audio.holdsVoice(call, grant))

        val owner = if (loseFocus) writer() else next()
        val current = gain(owner)
        val renewed = checkNotNull(owner.speechReceipt(current, grant))
        assertEquals(if (loseFocus) 5L else 6L, renewed.revision)
        start(2, first, old, last)
        assertEquals(SpokenResult.Shown, results.last())
        start(if (loseFocus) 2 else 3, owner, current, renewed)
        val drain = checkNotNull(clips.listener)
        for (stale in listOf(admitted, middle, last)) assertFalse(stop(stale))
        confirm(true)
        confirm(false)
        assertSame(drain, clips.listener)
        assertEquals(renewed, owner.speechReceipt(current, grant))
        assertEquals(1, clips.opens)
        assertEquals(2, clips.plays)
        assertEquals(1, clips.cuts)
        assertEquals(30, clips.cutMs)
        assertEquals(1, mixes.count { it.blip == "connect" })
        clips.drain(true)
        assertEquals(3, results.size)
        assertEquals(SpokenResult.Played, results.last())
        assertSame(grant, path.current.value)
        current.loss()
        assertTrue(audio.end(call))
        assertNull(path.current.value)
    }

    @Test fun aCancelledCallNeverConsultsItsRetiredWriterAfterTheGrantChanges() = with(Call()) {
        val admitted = checkNotNull(first.speechReceipt(old, grant))
        var reads = 0
        play(2) {
            reads++
            first.speechReceipt(old, grant) == admitted
        }
        val late = checkNotNull(clips.listener)
        clips.loseCutReply = true
        clips.onCut = { clips.drain(false) }
        player.cut(grant)
        rejectTick = true
        now++
        old.sample()
        assertNull(first.speechReceipt(old, grant))
        assertEquals(admitted, record)
        assertTrue(results.isEmpty())
        assertTrue(audio.end(call))
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        assertTrue(path.acquire(recording))
        val closedAt = reads
        late(true)
        assertEquals(closedAt, reads)
        assertEquals(listOf(SpokenResult.Cut), results)
        assertEquals(0f, player.fraction.floatValue, 0f)
        val replay = suspend { player.speak(marks, 2, recording) }
        replay.startCoroutine(Continuation(EmptyCoroutineContext) { results += it.getOrThrow() })
        val fresh = checkNotNull(clips.listener)
        player.cut(grant)
        late(false)
        late(true)
        assertSame(fresh, clips.listener)
        assertSame(recording, path.current.value)
        assertEquals(1, clips.cuts)
        assertEquals(2, clips.plays)
        assertEquals(1, clips.opens)
        clips.drain(true)
        assertEquals(listOf(SpokenResult.Cut, SpokenResult.Played), results)
        path.release(recording)
        assertNull(path.current.value)
    }

    private fun cachedStart(replaceListener: Boolean) = with(Call()) {
        start(2, first, old, record)
        val oldDrain = checkNotNull(clips.listener)
        assertEquals(200L, clips.positionMs)
        clips.drain(true)
        val second = next()
        val current = gain(second)
        val expected = record
        assertEquals(4L, expected.revision)
        assertEquals("L4", expected.frame.lineId)
        assertEquals(Status.Active, expected.status)

        var changed = false
        var retired: Visit? = null
        start(3, second, current, expected) {
            // Invalidate only the admission snapshot. The final read has no side effects.
            if (!changed) {
                changed = true
                if (replaceListener) {
                    current.loss()
                    retired = gain(writer()).also { it.loss() }
                } else {
                    now++
                    current.sample()
                }
            }
        }
        assertTrue(changed)
        assertEquals(listOf(SpokenResult.Played, SpokenResult.Shown), results)
        if (replaceListener) {
            assertEquals(expected.copy(revision = 7, status = Status.Paused), record)
            assertTrue(audio.canListen(call))
            assertNull(second.screen(current))
        } else {
            assertEquals(5L, record.revision)
            assertEquals(301L, record.frame.activeMs)
            assertNotNull(second.screen(current))
            assertEquals(3, mixes.size)
        }
        val live = if (replaceListener) writer() else second
        val fresh = if (replaceListener) gain(live) else current
        val active = record
        assertEquals(if (replaceListener) 8L else 5L, active.revision)
        assertEquals(Status.Active, active.status)
        start(3, second, current, expected)
        assertEquals(listOf(SpokenResult.Played, SpokenResult.Shown, SpokenResult.Shown), results)
        assertEquals(1, clips.plays)
        assertNull(clips.listener)
        assertSame(grant, path.current.value)

        start(3, live, fresh, active)
        val drain = checkNotNull(clips.listener)
        oldDrain(false)
        old.loss()
        retired?.loss()
        assertSame(drain, clips.listener)
        assertEquals(active, record)
        assertNotNull(live.screen(fresh))
        assertEquals(300L, clips.positionMs)
        assertEquals(400, clips.endMs)
        assertEquals(30, clips.endFadeMs)
        assertEquals(1, clips.opens)
        assertEquals(2, clips.plays)
        assertEquals(0, clips.cuts)
        assertEquals(1, mixes.count { it.blip == "connect" })
        clips.drain(true)
        assertEquals(SpokenResult.Played, results.last())
        assertTrue(audio.holdsVoice(call, grant))
        fresh.loss()
        assertTrue(audio.end(call))
        start(3, live, fresh, active)
        assertEquals(SpokenResult.Shown, results.last())
        assertNull(path.current.value)
        assertEquals(2, clips.plays)
    }
}
