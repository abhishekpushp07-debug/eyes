package studio.media

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.AssetId
import studio.media.audio.LineClips
import studio.media.audio.SpokenLinePlayer
import studio.media.audio.SpokenResult
import studio.media.call.CallAudio
import studio.media.call.CallMix
import studio.media.call.CallOccurrence
import studio.media.call.VoiceOwner
import studio.media.call.VoicePath
import studio.script.model.ir.SpokenMarks

internal class FakeLineClips : LineClips {
    var failPosition = false
    var onCut: () -> Unit = {}
    var onOpen: () -> Unit = {}
    var onQueued: () -> Unit = {}
    var onPosition: () -> Unit = {}
    override var positionMs = 0L
        get() {
            if (failPosition) error("position")
            val sample = field
            onPosition()
            return sample
        }
    var durationMs: Int? = 1000
    var opens = 0
    var plays = 0
    var cutMs: Int? = null
    var endMs = 0
    var endFadeMs = 0
    var cuts = 0
    var reject = false
    var failAfterQueue = false
    var failCut = false
    var loseCutReply = false
    var listener: ((Boolean) -> Unit)? = null

    override fun open(asset: AssetId): Int? {
        opens++
        onOpen()
        return durationMs
    }

    override fun play(fromMs: Int, untilMs: Int, fadeMs: Int, drained: (Boolean) -> Unit): Boolean {
        check(listener == null)
        if (reject) return false
        plays++
        positionMs = fromMs.toLong()
        endMs = untilMs
        endFadeMs = fadeMs
        listener = drained
        onQueued()
        if (failAfterQueue) error("queued")
        return true
    }

    override fun cut(fadeMs: Int) {
        cuts++
        if (failCut) throw LineClips.CutRejected()
        cutMs = fadeMs
        onCut()
        if (loseCutReply) error("lost stop reply")
    }

    fun drain(finished: Boolean) {
        val report = checkNotNull(listener)
        listener = null
        if (finished) positionMs = endMs.toLong()
        report(finished)
    }
}

class SpokenLinePlayerTest {
    private val clips = FakeLineClips()
    private val path = VoicePath()
    private val player = SpokenLinePlayer(clips, path)
    private val take = SpokenMarks(AssetId("take"), List(10) { it * 100 })
    private val results = mutableListOf<SpokenResult>()

    private fun start(index: Int, marks: SpokenMarks = take, owner: VoiceOwner = VoiceOwner(VoiceOwner.Kind.NOTE)) {
        launch { player.speak(marks, index, owner) }
    }

    private fun launch(run: suspend () -> SpokenResult) {
        run.startCoroutine(Continuation(EmptyCoroutineContext) { results += it.getOrThrow() })
    }

    @Test fun thirdLineUsesActualPositionAndEndsAtNextMark() {
        start(2)
        assertEquals(200L, clips.positionMs)
        assertEquals(300, clips.endMs)
        assertEquals(30, clips.endFadeMs)
        for ((position, expected) in listOf(190L to 0f, 200L to 0f, 250L to 0.5f, 301L to 1f)) {
            clips.positionMs = position
            assertEquals(expected, player.fraction.floatValue, 0f)
        }
        assertTrue(results.isEmpty())
        clips.drain(true)
        assertEquals(listOf(SpokenResult.Played), results)
        assertEquals(1f, player.fraction.floatValue, 0f)
        assertNull(path.current.value)
    }

    @Test fun tenSpansOpenOnceAndUseTheFileEndForTheLastLine() {
        clips.durationMs = 920
        repeat(10) { index ->
            start(index)
            assertEquals(index * 100L, clips.positionMs)
            if (index == 9) {
                assertEquals(920, clips.endMs)
                assertEquals(20, clips.endFadeMs)
            }
            clips.drain(true)
        }
        assertEquals(List(10) { SpokenResult.Played }, results)
        assertEquals(1, clips.opens)
        start(0, take.copy(asset = AssetId("other")))
        assertEquals(2, clips.opens)
        clips.drain(true)
    }

    @Test fun otherOwnerRejectsImmediatelyAndConnectedCallRetainsItsGrant() {
        val call = VoiceOwner(VoiceOwner.Kind.CALL)
        assertTrue(path.acquire(call))
        start(0)
        assertEquals(listOf(SpokenResult.Shown), results)
        assertEquals(0, clips.opens)
        start(0, owner = call)
        clips.drain(true)
        assertSame(call, path.current.value)
        assertEquals(SpokenResult.Played, results.last())
    }

    @Test fun cutFadesOnceAndKeepsThePathUntilDrainEvenWithStaleEvents() {
        val note = VoiceOwner(VoiceOwner.Kind.NOTE)
        start(1, owner = note)
        val stale = checkNotNull(clips.listener)
        player.cut()
        player.cut()
        assertEquals(30, clips.cutMs)
        assertEquals(1, clips.cuts)
        assertTrue(results.isEmpty())
        assertSame(note, path.current.value)
        start(2)
        assertEquals(listOf(SpokenResult.Shown), results)
        clips.drain(false)
        assertEquals(SpokenResult.Cut, results.last())
        assertNull(path.current.value)
        start(2)
        player.cut(note)
        stale(true)
        assertEquals(1, clips.cuts)
        assertEquals(2, results.size)
        clips.drain(true)
        assertEquals(SpokenResult.Played, results.last())
    }

    @Test fun badInputAndDefiniteRejectionLeaveThePathFree() {
        start(-1)
        start(10)
        start(0, take.copy(startsMs = listOf(80, 70)))
        start(0, take.copy(startsMs = listOf(0, 1001)))
        clips.reject = true
        start(2)
        clips.durationMs = null
        start(0, take.copy(asset = AssetId("missing")))
        assertEquals(List(6) { SpokenResult.Shown }, results)
        assertEquals(0, clips.plays)
        assertNull(path.current.value)
    }

    @Test fun grantRevokedWhileOpeningPreventsPlayback() {
        val call = VoiceOwner(VoiceOwner.Kind.CALL)
        assertTrue(path.acquire(call))
        clips.onOpen = { path.release(call) }
        start(0, owner = call)
        assertEquals(listOf(SpokenResult.Shown), results)
        assertEquals(0, clips.plays)
    }

    @Test fun failedPositionReadKeepsLastSample() {
        start(0)
        clips.positionMs = 25
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        clips.failPosition = true
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        clips.drain(true)
    }

    @Test fun olderPositionReadCannotOverwriteANewerFrameOnTheSameLine() {
        start(2)
        clips.positionMs = 225
        clips.onPosition = {
            clips.onPosition = {}
            clips.positionMs = 275
            assertEquals(0.75f, player.fraction.floatValue, 0f)
        }
        assertEquals(0.75f, player.fraction.floatValue, 0f)
        clips.failPosition = true
        assertEquals(0.75f, player.fraction.floatValue, 0f)
        clips.drain(true)
    }

    @Test fun failedNestedReadLeavesThePendingSampleUsable() {
        start(2)
        clips.positionMs = 225
        clips.onPosition = {
            clips.failPosition = true
            assertEquals(0f, player.fraction.floatValue, 0f)
        }
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        clips.drain(true)
    }

    @Test fun cutDuringSampleFreezesTheCaptionAndHoldsTheGrantUntilDrain() {
        val note = VoiceOwner(VoiceOwner.Kind.NOTE)
        start(2, owner = note)
        val stale = checkNotNull(clips.listener)
        clips.positionMs = 225
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        clips.positionMs = 275
        clips.onPosition = { player.cut(note) }
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        clips.onPosition = { throw AssertionError("unexpected sample during fade") }
        clips.positionMs = 290
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        assertEquals(1, clips.cuts)
        assertEquals(30, clips.cutMs)
        assertTrue(results.isEmpty())
        assertSame(note, path.current.value)
        clips.drain(false)
        assertEquals(0f, player.fraction.floatValue, 0f)
        assertNull(path.current.value)
        val replacement = VoiceOwner(VoiceOwner.Kind.NOTE)
        assertTrue(path.acquire(replacement))
        stale(false)
        assertSame(replacement, path.current.value)
        assertEquals(listOf(SpokenResult.Cut), results)
    }

    @Test fun failedInlineCutKeepsSamplingAndRetryLeavesTheCallGrantAlone() {
        val call = VoiceOwner(VoiceOwner.Kind.CALL)
        assertTrue(path.acquire(call))
        start(2, owner = call)
        clips.failCut = true
        clips.onPosition = { player.cut(call) }
        clips.positionMs = 225
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        clips.failCut = false
        clips.positionMs = 275
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        assertEquals(2, clips.cuts)
        clips.drain(false)
        assertEquals(listOf(SpokenResult.Cut), results)
        assertSame(call, path.current.value)
    }

    @Test fun lostStopReplyDuringReadFreezesTheCaptionUntilConfirmedSilence() {
        val note = VoiceOwner(VoiceOwner.Kind.NOTE)
        start(2, owner = note)
        val stale = checkNotNull(clips.listener)
        clips.positionMs = 225
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        clips.loseCutReply = true
        clips.onPosition = { player.cut(note) }
        clips.positionMs = 275
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        assertEquals(30, clips.cutMs)
        clips.onPosition = { throw AssertionError("read after uncertain stop") }
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        assertTrue(results.isEmpty())
        val call = VoiceOwner(VoiceOwner.Kind.CALL)
        assertFalse(path.acquire(call))
        assertSame(note, path.current.value)
        clips.drain(false)
        assertEquals(listOf(SpokenResult.Cut), results)
        assertTrue(path.acquire(call))
        stale(true)
        assertSame(call, path.current.value)
        assertEquals(0f, player.fraction.floatValue, 0f)
    }

    @Test fun lostStopReplyCannotRetryEvenIfTheBorrowedLineFinishesNaturally() {
        val call = VoiceOwner(VoiceOwner.Kind.CALL)
        assertTrue(path.acquire(call))
        start(2, owner = call)
        clips.loseCutReply = true
        player.cut(call)
        clips.loseCutReply = false
        repeat(2) { player.cut(call) }
        assertEquals(1, clips.cuts)
        assertTrue(results.isEmpty())
        clips.drain(true)
        assertEquals(listOf(SpokenResult.Played), results)
        assertEquals(1f, player.fraction.floatValue, 0f)
        assertSame(call, path.current.value)
    }

    @Test fun inlineDrainBeforeLostStopReplyRequiresFreshSilenceOnTheSameLine() {
        val note = VoiceOwner(VoiceOwner.Kind.NOTE)
        val call = VoiceOwner(VoiceOwner.Kind.CALL)
        start(2, owner = note)
        clips.positionMs = 225
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        val report = checkNotNull(clips.listener)
        clips.loseCutReply = true
        clips.onCut = {
            report(true)
            assertFalse(path.acquire(call))
            assertTrue(results.isEmpty())
        }
        repeat(2) { player.cut(note) }
        assertEquals(1, clips.cuts)
        assertTrue(results.isEmpty())
        assertSame(note, path.current.value)
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        clips.drain(false)
        assertEquals(listOf(SpokenResult.Cut), results)
        assertTrue(path.acquire(call))
        report(true)
        assertSame(call, path.current.value)
        assertEquals(0f, player.fraction.floatValue, 0f)
        assertEquals(1, results.size)
    }

    @Test fun inlineDrainWaitsForStopReturnAndKeepsTheBorrowedGrant() {
        val call = VoiceOwner(VoiceOwner.Kind.CALL)
        assertTrue(path.acquire(call))
        start(2, owner = call)
        val stale = checkNotNull(clips.listener)
        clips.onCut = {
            clips.drain(false)
            stale(true)
            assertTrue(results.isEmpty())
            assertSame(call, path.current.value)
        }
        player.cut(call)
        assertEquals(listOf(SpokenResult.Cut), results)
        start(3, owner = call)
        stale(false)
        assertEquals(1, results.size)
        clips.drain(true)
        assertEquals(listOf(SpokenResult.Cut, SpokenResult.Played), results)
        assertSame(call, path.current.value)
    }

    @Test fun lostStopDuringCallTurnoverKeepsThePausedGrantUntilTheOriginalDrain() {
        val audio = CallAudio(path) {}
        val old = CallOccurrence(true)
        val next = CallOccurrence(false)
        assertTrue(audio.select(old))
        val listener = checkNotNull(audio.listen(old, null, "line"))
        val grant = checkNotNull(path.current.value)
        start(2, owner = grant)
        val report = checkNotNull(clips.listener)
        clips.loseCutReply = true
        clips.onCut = { report(true) }
        assertTrue(audio.pause(old, listener))
        player.cut(grant)
        assertTrue(results.isEmpty())
        assertTrue(audio.holdsVoice(old, grant))
        assertFalse(path.acquire(VoiceOwner(VoiceOwner.Kind.RECORDING)))
        start(2, owner = grant)
        assertEquals(listOf(SpokenResult.Shown), results)
        assertEquals(1, clips.plays)
        clips.drain(false)
        assertEquals(listOf(SpokenResult.Shown, SpokenResult.Cut), results)
        assertTrue(audio.holdsVoice(old, grant))

        assertTrue(audio.select(next))
        val fresh = checkNotNull(audio.listen(next, null, "line"))
        val replacement = checkNotNull(path.current.value)
        assertFalse(audio.holdsVoice(next, grant))
        start(2, owner = replacement)
        clips.positionMs = 225
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        report(true)
        report(false)
        player.cut(grant)
        assertTrue(audio.listening(next, fresh))
        assertSame(replacement, path.current.value)
        assertEquals(1, clips.cuts)
        assertEquals(2, results.size)
        clips.failPosition = true
        assertEquals(0.25f, player.fraction.floatValue, 0f)
        clips.drain(true)
        assertEquals(SpokenResult.Played, results.last())
        assertTrue(audio.holdsVoice(next, replacement))
        assertTrue(audio.end(next))
        assertNull(path.current.value)
    }

    @Test fun delayedPauseAndDrainCannotStopTheSameLineOnFreshCallFocus() {
        val audio = CallAudio(path) {}
        val call = CallOccurrence(true)
        assertTrue(audio.select(call))
        val old = checkNotNull(audio.listen(call, null, "line"))
        val grant = checkNotNull(path.current.value)
        fun pause(listener: CallAudio.Listener) {
            if (audio.pause(call, listener)) player.cut(grant)
        }
        start(2, owner = grant)
        val report = checkNotNull(clips.listener)
        clips.loseCutReply = true
        pause(old)
        assertTrue(audio.holdsVoice(call, grant))
        assertTrue(results.isEmpty())
        clips.drain(false)
        val fresh = checkNotNull(audio.listen(call, null, "line"))
        start(2, owner = grant)
        pause(old)
        report(true)
        assertTrue(audio.listening(call, fresh))
        assertSame(grant, path.current.value)
        assertEquals(1, clips.cuts)
        assertEquals(listOf(SpokenResult.Cut), results)
        clips.loseCutReply = false
        pause(fresh)
        assertEquals(2, clips.cuts)
        clips.drain(false)
        assertEquals(listOf(SpokenResult.Cut, SpokenResult.Cut), results)
        assertTrue(audio.holdsVoice(call, grant))
        assertTrue(audio.end(call))
        assertNull(path.current.value)
    }

    @Test fun delayedRingLossCannotMuteTheReplacementRingOrCutItsAnsweredLine() {
        val mixes = mutableListOf<CallMix>()
        val audio = CallAudio(path) { mixes += it }
        val call = CallOccurrence(true)
        assertTrue(audio.select(call))
        val old = checkNotNull(audio.listenRing(call))
        assertTrue(audio.pause(call, old))
        val current = checkNotNull(audio.listenRing(call))
        assertFalse(audio.pause(call, old))
        assertTrue(audio.ringing(call, current))
        assertNull(audio.listen(call, null, "line"))
        val ring = CallMix(cueLoop = "ring", ringHaptic = true)
        assertEquals(listOf(ring, CallMix(), ring), mixes)
        assertNull(path.current.value)

        assertTrue(audio.pause(call, current))
        val connected = checkNotNull(audio.listen(call, null, "line"))
        val grant = checkNotNull(path.current.value)
        start(2, owner = grant)
        clips.positionMs = 275
        clips.onPosition = {
            for (stale in listOf(old, current)) {
                if (audio.pause(call, stale)) player.cut(grant)
            }
        }
        assertEquals(0.75f, player.fraction.floatValue, 0f)
        assertTrue(audio.listening(call, connected))
        assertEquals(listOf(ring, CallMix(), ring, CallMix(), CallMix(blip = "connect", line = "line")), mixes)
        assertEquals(0, clips.cuts)
        clips.drain(true)
        assertEquals(listOf(SpokenResult.Played), results)
        assertTrue(audio.end(call))
        assertNull(path.current.value)
        assertFalse(audio.select(call))
    }

    @Test fun failedAnswerLeavesRecordingAloneAndFreshFocusCannotReviveTheRing() {
        val audio = CallAudio(path) {}
        val call = CallOccurrence(false)
        assertTrue(audio.select(call))
        val ring = checkNotNull(audio.listenRing(call))
        assertTrue(audio.pause(call, ring))
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        start(2, owner = recording)
        assertNull(audio.listen(call, null, "line"))
        assertNull(audio.listenRing(call))
        assertFalse(audio.pause(call, ring))
        assertSame(recording, path.current.value)
        assertEquals(0, clips.cuts)
        assertEquals(1, clips.plays)
        clips.drain(true)
        assertNull(path.current.value)

        val connected = checkNotNull(audio.listen(call, null, "line"))
        val grant = checkNotNull(path.current.value)
        start(2, owner = grant)
        assertFalse(audio.pause(call, ring))
        assertTrue(audio.listening(call, connected))
        assertTrue(audio.pause(call, connected))
        clips.loseCutReply = true
        player.cut(grant)
        assertNull(audio.listenRing(call))
        assertSame(grant, path.current.value)
        assertEquals(listOf(SpokenResult.Played), results)
        clips.drain(false)
        assertEquals(listOf(SpokenResult.Played, SpokenResult.Cut), results)
        assertTrue(audio.end(call))
        assertNull(path.current.value)
    }

    @Test fun releasingARecordingCannotConfirmARetiredRingOrStartALine() {
        val mixes = mutableListOf<CallMix>()
        val audio = CallAudio(path) { mixes += it }
        val call = CallOccurrence(true)
        assertTrue(audio.select(call))
        val ring = checkNotNull(audio.listenRing(call))
        assertTrue(audio.pause(call, ring))
        assertTrue(audio.retireRing(call))
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        start(2, owner = recording)
        assertNull(audio.listenSelected(call, null, "line") { true })
        assertSame(recording, path.current.value)
        assertTrue(audio.ringRetired(call))
        assertFalse(audio.pause(call, ring))
        clips.drain(true)

        repeat(2) {
            assertNull(audio.listen(call, null, "line"))
            assertNull(audio.listenSelected(call, null, "line") { false })
            assertNull(audio.listenRing(call))
            assertNull(path.current.value)
        }
        assertTrue(audio.ringRetired(call))
        assertTrue(audio.end(call))
        assertFalse(audio.ringRetired(call))
        assertEquals(listOf(CallMix(cueLoop = "ring", ringHaptic = true), CallMix()), mixes)
        assertEquals(listOf(SpokenResult.Played), results)
        assertEquals(1, clips.plays)
        assertEquals(0, clips.cuts)
    }

    @Test fun replacingFirstFocusDuringOpenCannotQueueTheOldLineOnTheSameGrant() {
        val mixes = mutableListOf<CallMix>()
        val audio = CallAudio(path) { mixes += it }
        val call = CallOccurrence(true)
        assertTrue(audio.select(call))
        val ring = checkNotNull(audio.listenRing(call))
        assertTrue(audio.pause(call, ring))
        assertTrue(audio.retireRing(call))
        var confirmed = false
        fun focus() = audio.listenSelected(call, null, "line") { confirmed }
        assertNull(focus())
        confirmed = true
        val first = checkNotNull(focus())
        val grant = checkNotNull(path.current.value)
        fun speak(listener: CallAudio.Listener) = launch {
            player.speakCall(take, 2, grant) { confirmed && audio.listening(call, listener) }
        }
        lateinit var fresh: CallAudio.Listener
        clips.onOpen = {
            assertTrue(audio.pause(call, first))
            fresh = checkNotNull(focus())
            assertSame(grant, path.current.value)
        }
        speak(first)
        assertEquals(0, clips.plays)
        assertEquals(listOf(SpokenResult.Shown), results)
        assertTrue(audio.listening(call, fresh))
        speak(first)
        assertEquals(0, clips.plays)
        speak(fresh)
        assertEquals(1, clips.opens)
        assertEquals(1, clips.plays)
        assertEquals(200L, clips.positionMs)
        assertEquals(300, clips.endMs)
        assertEquals(30, clips.endFadeMs)
        clips.positionMs = 275
        clips.onPosition = {
            for (stale in listOf(ring, first)) {
                if (audio.pause(call, stale)) player.cut(grant)
            }
        }
        assertEquals(0.75f, player.fraction.floatValue, 0f)
        assertEquals(0, clips.cuts)
        clips.drain(true)
        assertEquals(listOf(SpokenResult.Shown, SpokenResult.Shown, SpokenResult.Played), results)
        assertEquals(1, mixes.count { it.blip == "connect" })
        assertTrue(audio.holdsVoice(call, grant))
        assertTrue(audio.end(call))
        assertNull(path.current.value)
    }

    @Test fun aNewDirectorReceiptCanWithdrawTheSecondLineWithoutChangingTheListener() {
        replaceDuringCachedStart(replaceListener = false)
    }

    @Test fun aNewListenerCanWithdrawTheSecondLineWithoutChangingTheReceipt() {
        replaceDuringCachedStart(replaceListener = true)
    }

    private fun replaceDuringCachedStart(replaceListener: Boolean) {
        val audio = CallAudio(path) {}
        val call = CallOccurrence(true)
        assertTrue(audio.select(call))
        fun focus() = checkNotNull(audio.listenSelected(call, null, "line") { true })
        val first = focus()
        val grant = checkNotNull(path.current.value)
        launch { player.speakCall(take, 2, grant) { audio.listening(call, first) } }
        val oldDrain = checkNotNull(clips.listener)
        clips.drain(true)

        val receipt = Any()
        var selected = receipt
        var listener = first
        fun second(expected: Any, focus: CallAudio.Listener, afterRead: () -> Unit = {}) = launch {
            player.speakCall(take, 3, grant) {
                val live = selected === expected && audio.holdsVoice(call, grant) && audio.listening(call, focus)
                afterRead()
                live
            }
        }
        // A synchronous director callback can invalidate a snapshot before the read returns.
        second(receipt, first) {
            if (replaceListener) {
                if (listener === first) {
                    assertTrue(audio.pause(call, first))
                    listener = focus()
                }
            } else selected = Any()
        }
        assertEquals(listOf(SpokenResult.Played, SpokenResult.Shown), results)
        second(receipt, first)
        assertEquals(1, clips.plays)
        assertNull(clips.listener)
        assertTrue(audio.listening(call, listener))
        assertSame(grant, path.current.value)
        second(selected, listener)
        oldDrain(false)
        assertEquals(1, clips.opens)
        assertEquals(2, clips.plays)
        assertEquals(300L, clips.positionMs)
        assertEquals(400, clips.endMs)
        assertEquals(30, clips.endFadeMs)
        assertEquals(0, clips.cuts)
        clips.drain(true)
        assertTrue(audio.holdsVoice(call, grant))
        assertTrue(audio.end(call))
        second(selected, listener)
        assertNull(path.current.value)
        assertEquals(2, clips.plays)
        assertEquals(
            listOf(SpokenResult.Played, SpokenResult.Shown, SpokenResult.Shown, SpokenResult.Played, SpokenResult.Shown),
            results,
        )
    }

    @Test fun aMissingOrFailedFocusReadNeverAcquiresOrReleasesTheVoice() {
        val grant = VoiceOwner(VoiceOwner.Kind.CALL)
        launch { player.speakCall(take, 2, grant) { true } }
        assertNull(path.current.value)
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        assertTrue(path.acquire(recording))
        launch { player.speakCall(take, 2, recording) { true } }
        assertSame(recording, path.current.value)
        path.release(recording)
        assertTrue(path.acquire(grant))
        launch { player.speakCall(take, 2, grant) { false } }
        assertEquals(0, clips.opens)
        launch {
            player.speakCall(take, 2, grant) {
                if (clips.opens > 0) error("lost confirmation")
                true
            }
        }
        assertSame(grant, path.current.value)
        assertEquals(1, clips.opens)
        assertEquals(0, clips.plays)
        assertEquals(List(4) { SpokenResult.Shown }, results)
    }

    @Test fun focusRenewedInsideCachedPlayCutsOnlyTheOldLineAndWaitsForItsDrain() {
        val audio = CallAudio(path) {}
        val call = CallOccurrence(true)
        assertTrue(audio.select(call))
        fun focus() = checkNotNull(audio.listen(call, null, "line"))
        val first = focus()
        val grant = checkNotNull(path.current.value)
        fun speak(index: Int, listener: CallAudio.Listener) = launch {
            player.speakCall(take, index, grant) { audio.listening(call, listener) }
        }
        speak(2, first)
        clips.drain(true)
        lateinit var fresh: CallAudio.Listener
        clips.onQueued = {
            clips.onQueued = {}
            assertTrue(audio.pause(call, first))
            fresh = focus()
        }
        clips.loseCutReply = true
        clips.onCut = { checkNotNull(clips.listener)(true) }
        speak(3, first)
        assertEquals(1, clips.cuts)
        assertEquals(30, clips.cutMs)
        assertEquals(listOf(SpokenResult.Played), results)
        assertSame(grant, path.current.value)
        val late = checkNotNull(clips.listener)
        speak(3, fresh)
        assertEquals(SpokenResult.Shown, results.last())
        assertEquals(2, clips.plays)
        clips.drain(true)
        assertEquals(SpokenResult.Cut, results.last())
        speak(3, fresh)
        late(false)
        late(true)
        assertTrue(audio.listening(call, fresh))
        assertEquals(1, clips.opens)
        assertEquals(3, clips.plays)
        assertEquals(300L, clips.positionMs)
        assertEquals(400, clips.endMs)
        assertEquals(30, clips.endFadeMs)
        assertEquals(1, clips.cuts)
        clips.drain(true)
        assertEquals(listOf(SpokenResult.Played, SpokenResult.Shown, SpokenResult.Cut, SpokenResult.Played), results)
        assertTrue(audio.end(call))
        assertNull(path.current.value)
    }

    @Test fun uncertainStartAndFailedCutNeverStandInForSilence() {
        clips.failAfterQueue = true
        clips.failCut = true
        val owner = VoiceOwner(VoiceOwner.Kind.NOTE)
        start(1, owner = owner)
        assertSame(owner, path.current.value)
        assertEquals(1, clips.cuts)
        clips.failCut = false
        player.cut(owner)
        assertEquals(2, clips.cuts)
        assertTrue(results.isEmpty())
        clips.drain(false)
        assertEquals(listOf(SpokenResult.Cut), results)
        assertNull(path.current.value)
    }
}
