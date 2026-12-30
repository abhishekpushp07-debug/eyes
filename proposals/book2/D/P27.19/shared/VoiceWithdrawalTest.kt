package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Track
import studio.apps.recorder.play.RecordingView
import studio.engine.query.RecordingRow
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.media.call.*

class VoiceWithdrawalTest : RecordingPlayback.VoiceClip {
    private val path = VoicePath()
    private val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
    private val mixes = mutableListOf<CallMix>()
    private val calls = CallAudio(path) { mixes += it }
    private val call = CallOccurrence(false)
    private val selection = RecordingPlayback.Selection()
    private val track = Track(listOf(Caption(200, "A"), Caption(5000, "B")), 8000)
    private val live by lazy { RecordingPlayback(track, selection.select(track, this)) { error("late reveal") } }
    private val events = mutableListOf<String>()
    private var sounding = false
    private lateinit var finished: RecordingPlayback
    private var interrupt = false
    private var loseReply = false
    private var atStart = false
    private var pendingFade = false
    private var loseFocus = false
    private var duringPause = {}
    private var queued = {}

    init {
        assertTrue(path.acquire(recording))
        assertTrue(calls.select(call))
        selection.focus(true)
    }

    override val positionMs = 300L
    override fun seek(toMs: Long) {
        assertFalse(finished.playing)
        withdraw(finished)
        events += "seek $toMs"
        check(!interrupt) { "seek interrupted" }
    }

    private fun withdraw(owner: RecordingPlayback = live) {
        selection.withdraw()
        assertTrue(owner.isClosed)
        assertFalse(owner.playing)
        assertSame(recording, path.current.value)
        assertFalse(calls.resumeConnected(call, null, "B"))
        assertEquals(listOf(CallMix()), mixes)
        mixes.clear()
        val successor = object : RecordingPlayback.VoiceClip by this {}
        assertFailsWith<IllegalStateException> { selection.select(track, successor) }
    }

    override fun play(fromMs: Long, untilMs: Long) {
        queued = live.hurryAction()
        if (loseFocus) selection.focus(false)
        if (atStart) withdraw()
        sounding = true
        events += "play $fromMs..<$untilMs"
    }

    override fun fadeOut(durationMs: Long) {
        withdraw()
        sounding = pendingFade
        events += "fade $durationMs"
    }

    override fun pause() {
        events += "pause"
        duringPause()
        sounding = false
    }

    override fun confirmSilence(): Boolean {
        events += "confirm"
        check(!loseReply) { "silence reply lost" }
        return !sounding
    }

    override fun release() {
        events += "release"
        path.release(recording)
    }

    private fun checkCall(expected: List<String>, owner: RecordingPlayback = live) {
        assertNull(path.current.value)
        assertTrue(calls.resumeConnected(call, null, "B"))
        val grant = assertNotNull(path.current.value)
        assertEquals(VoiceOwner.Kind.CALL, grant.kind)
        path.release(recording) // A late acknowledgement for the old handle.
        repeat(2) {
            queued()
            owner.finishLine(0)
            owner.seekLine(0)
            owner.play()
            owner.close()
            selection.withdraw()
        }
        assertSame(grant, path.current.value)
        assertEquals(listOf(CallMix(blip = "connect", line = "B")), mixes)
        assertEquals(expected + listOf("confirm", "release"), events)
        assertTrue(calls.end(call))
        assertNull(path.current.value)
    }

    @Test fun withdrawalDuringStartStopsTheCommittedOutputBeforeAdmittingACall() {
        atStart = true
        live.beginLine(0)
        checkCall(listOf("play 200..<5000", "pause"))
    }

    @Test fun withdrawalDuringHurryWaitsForTheFadeWithoutRevealingTheLine() {
        live.beginLine(0)
        queued()
        checkCall(listOf("play 200..<5000", "fade 40"))
    }

    @Test fun lossDuringStartPausesTheCommittedVoiceAndRequiresExplicitResume() {
        loseFocus = true
        live.beginLine(0)
        val stale = queued
        assertFalse(sounding)
        assertFalse(live.playing)
        assertEquals(200L, live.positionMs)
        assertSame(recording, path.current.value)
        selection.focus(true)
        assertFalse(sounding)
        loseFocus = false
        live.play()
        stale()
        assertTrue(sounding)
        selection.withdraw()
        checkCall(listOf("play 200..<5000", "pause", "confirm", "play 200..<5000", "pause"))
    }

    @Test fun lossThenWithdrawalDuringStartPausesOnce() {
        loseFocus = true
        atStart = true
        live.beginLine(0)
        checkCall(listOf("play 200..<5000", "pause"))
    }

    @Test fun withdrawalInsideDeferredPauseDoesNotPauseTwice() {
        loseFocus = true
        duringPause = { withdraw() }
        live.beginLine(0)
        checkCall(listOf("play 200..<5000", "pause"))
    }

    @Test fun focusWithdrawalWaitsForThePauseBeforeAllowingTheNextCall() {
        duringPause = { withdraw() }
        live.beginLine(0)
        selection.focus(false)
        assertFalse(sounding)
        assertEquals(300L, live.positionMs)
        checkCall(listOf("play 200..<5000", "pause"))
    }

    @Test fun liveCompletionWithdrawalCannotRevealOrReleaseEarly() {
        duringPause = {
            live.beginLine(0)
            assertFalse(live.playing)
            withdraw()
        }
        live.beginLine(0)
        live.finishLine(0)
        assertFalse(sounding)
        checkCall(listOf("play 200..<5000", "pause"))
    }

    @Test fun lostPauseReplyLeavesTheGrantQuarantinedEvenAfterWithdrawal() {
        duringPause = {
            selection.focus(true)
            live.play()
            assertFalse(live.playing)
            live.finishLine(0)
            sounding = false
            withdraw()
            error("pause reply lost")
        }
        live.beginLine(0)
        val failure = assertFailsWith<IllegalStateException> { selection.focus(false) }
        assertEquals("pause reply lost", failure.message)
        assertTrue(live.isClosed)
        repeat(2) {
            queued()
            live.finishLine(0)
            live.play()
            live.close()
            selection.withdraw()
            val next = object : RecordingPlayback.VoiceClip by this {}
            assertFailsWith<IllegalStateException> { selection.select(track, next) }
        }
        assertFalse(calls.resumeConnected(call, null, "B"))
        assertSame(recording, path.current.value)
        assertEquals(listOf("play 200..<5000", "pause"), events)
    }

    @Test fun aFailedPauseCannotPublishAReplacementCheckpoint() {
        val rows = track.lines.map {
            RecordingView.Entry(RecordingRow(it.markMs, ContactId("a"), it.text, false),
                RecordingView.MessageTarget(ThreadId("t"), it.text))
        }
        val take = Track.finished(rows, track.durationMs)
        val screens = selection.Finished("take", take, { null }, {})
        val copy = RecordingView.Selection.Saved("take", 0, null)
        val handle = object : RecordingPlayback.VoiceClip by this {
            override fun seek(toMs: Long) { events += "seek $toMs" }
            override fun play(fromMs: Long, untilMs: Long) {
                sounding = true
                events += "play $fromMs..<$untilMs"
            }
        }
        val grant = selection.select(take, handle)
        val view = assertNotNull(screens.replace(grant, copy))
        view.scrubber.play()
        duringPause = {
            assertNull(screens.save(view))
            view.scrubber.seek(5000)
            error("pause interrupted")
        }
        val failure = assertFailsWith<IllegalStateException> { view.scrubber.pause() }
        assertEquals("pause interrupted", failure.message)
        assertTrue(view.scrubber.isClosed)
        assertFalse(view.scrubber.playing)
        assertEquals(300L, view.scrubber.positionMs)
        assertTrue(sounding)
        selection.withdraw()
        for (save in listOf(copy, copy.copy())) {
            assertNull(screens.save(view))
            assertNull(screens.replace(grant, save))
            assertNull(screens.replaceMuted(save) { 0L })
        }
        assertFalse(calls.resumeConnected(call, null, "B"))
        assertSame(recording, path.current.value)
        assertEquals(listOf("seek 0", "play 0..<8000", "pause"), events)
    }

    @Test fun unresolvedFadeWithholdsThePathAndCannotBeRetried() {
        pendingFade = true
        live.beginLine(0)
        assertFailsWith<IllegalStateException> { queued() }
        queued()
        selection.withdraw()
        assertFalse(calls.resumeConnected(call, null, "B"))
        assertSame(recording, path.current.value)
        assertEquals(listOf("play 200..<5000", "fade 40", "confirm"), events)
        val other = object : RecordingPlayback.VoiceClip by this {}
        assertFailsWith<IllegalStateException> { selection.select(track, other) }
    }

    @Test fun pausedSeekCommitsBeforeSilenceAndBeforeTheNextCall() {
        finished = RecordingPlayback(track, selection.select(track, this))
        finished.seekLine(1)
        checkCall(listOf("seek 5000"), finished)
    }

    @Test fun interruptedPausedSeekStillRetiresOnceBeforeTheNextCall() {
        finished = RecordingPlayback(track, selection.select(track, this))
        interrupt = true
        val failure = assertFailsWith<IllegalStateException> { finished.seekLine(1) }
        assertEquals("seek interrupted", failure.message)
        checkCall(listOf("seek 5000"), finished)
    }

    @Test fun lostAcknowledgementRequiresIndependentReconciliationBeforeACall() {
        finished = RecordingPlayback(track, selection.select(track, this))
        interrupt = true
        loseReply = true
        val failure = assertFailsWith<IllegalStateException> { finished.seekLine(1) }
        assertEquals("seek interrupted", failure.message)
        assertEquals("silence reply lost", failure.suppressed.single().message)
        loseReply = false
        repeat(2) {
            finished.close()
            selection.withdraw()
            val next = object : RecordingPlayback.VoiceClip by this {}
            assertFailsWith<IllegalStateException> { selection.select(track, next) }
        }
        assertFalse(calls.resumeConnected(call, null, "B"))
        assertSame(recording, path.current.value)
        assertEquals(listOf("seek 5000", "confirm"), events)
        mixes.clear()
        // Independent host observes silence on this exact grant. The retired cursor cannot retry.
        assertFalse(sounding)
        path.release(recording)
        assertTrue(calls.resumeConnected(call, null, "B"))
        val successor = assertNotNull(path.current.value)
        assertEquals(VoiceOwner.Kind.CALL, successor.kind)
        path.release(recording)
        finished.seekLine(0)
        finished.play()
        finished.close()
        selection.withdraw()
        assertSame(successor, path.current.value)
        assertEquals(listOf("seek 5000", "confirm"), events)
        assertEquals(listOf(CallMix(blip = "connect", line = "B")), mixes)
        assertTrue(calls.end(call))
    }

    @Test fun restoreReplacementWaitsForTheOldSeekToReturn() {
        lateinit var reserved: RecordingPlayback.Selection.Occurrence
        val replacement = object : RecordingPlayback.VoiceClip by this {
            override fun release() { events += "unused release" }
        }
        val old = object : RecordingPlayback.VoiceClip by this {
            override fun seek(toMs: Long) {
                reserved = selection.select(track, replacement)
                assertFalse(reserved.availableFor(track))
                assertSame(recording, path.current.value)
                events += "seek $toMs"
            }
        }
        finished = RecordingPlayback(track, selection.select(track, old))
        finished.seekLine(1)
        assertTrue(finished.isClosed)
        assertTrue(reserved.availableFor(track))
        selection.withdraw()
        assertEquals(listOf("seek 5000", "confirm", "release", "confirm", "unused release"), events)
    }

    @Test fun missingConfirmationQuarantinesTheReservationUntilUnusedHandleWithdrawal() {
        lateinit var reserved: RecordingPlayback.Selection.Occurrence
        val replacement = object : RecordingPlayback.VoiceClip by this {
            override fun confirmSilence() = true
            override fun release() { events += "unused release" }
        }
        val old = object : RecordingPlayback.VoiceClip by this {
            override fun seek(toMs: Long) {
                reserved = selection.select(track, replacement)
                assertFailsWith<IllegalStateException> { RecordingPlayback(track, reserved) }
                events += "seek $toMs"
            }
        }
        loseReply = true
        finished = RecordingPlayback(track, selection.select(track, old))
        val failure = assertFailsWith<IllegalStateException> { finished.seekLine(1) }
        assertEquals("silence reply lost", failure.message)
        assertTrue(finished.isClosed)
        repeat(2) {
            assertFalse(reserved.availableFor(track))
            assertFailsWith<IllegalStateException> { RecordingPlayback(track, reserved) }
            selection.withdraw()
        }
        assertEquals(listOf("seek 5000", "confirm", "unused release"), events)
        assertFalse(calls.resumeConnected(call, null, "B"))
        assertSame(recording, path.current.value)
    }
}
