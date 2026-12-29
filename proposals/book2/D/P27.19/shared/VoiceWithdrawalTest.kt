package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Track
import studio.media.call.*

class VoiceWithdrawalTest : RecordingPlayback.VoiceClip {
    private val path = VoicePath()
    private val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
    private val mixes = mutableListOf<CallMix>()
    private val calls = CallAudio(path) { mixes += it }
    private val call = CallOccurrence(false)
    private val selection = RecordingPlayback.Selection()
    private val track = Track(listOf(Caption(200, "A"), Caption(5000, "B")), 8000)
    private val live = RecordingPlayback(track, selection.select(track, this)) { error("late reveal") }
    private val events = mutableListOf<String>()
    private var sounding = false
    private var atStart = false
    private var pendingFade = false
    private var loseFocus = false
    private var atPause = false
    private var queued = {}

    init {
        assertTrue(path.acquire(recording))
        assertTrue(calls.select(call))
        selection.focus(true)
    }

    override val positionMs = 300L
    override fun seek(toMs: Long) = error("unexpected seek")

    private fun withdraw() {
        selection.withdraw()
        assertTrue(live.isClosed)
        assertFalse(live.playing)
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
        if (atPause) withdraw()
        sounding = false
    }

    override fun confirmSilence(): Boolean {
        events += "confirm"
        return !sounding
    }

    override fun release() {
        events += "release"
        path.release(recording)
    }

    private fun checkCall(expected: List<String>) {
        assertNull(path.current.value)
        assertTrue(calls.resumeConnected(call, null, "B"))
        val grant = assertNotNull(path.current.value)
        assertEquals(VoiceOwner.Kind.CALL, grant.kind)
        repeat(2) {
            queued()
            live.finishLine(0)
            live.play()
            live.close()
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
        checkCall(listOf("play 200..<5000", "pause", "play 200..<5000", "pause"))
    }

    @Test fun lossThenWithdrawalDuringStartPausesOnce() {
        loseFocus = true
        atStart = true
        live.beginLine(0)
        checkCall(listOf("play 200..<5000", "pause"))
    }

    @Test fun withdrawalInsideDeferredPauseDoesNotPauseTwice() {
        loseFocus = true
        atPause = true
        live.beginLine(0)
        checkCall(listOf("play 200..<5000", "pause"))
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
}
