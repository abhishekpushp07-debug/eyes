package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Track

class RepeatStartTest : RecordingPlayback.VoiceClip {
    private val track = Track(listOf(Caption(200, "A"), Caption(5000, "B")), 8000)
    private val bus = RecordingPlayback.Selection().apply { focus(true) }
    private val events = mutableListOf<String>()
    private val player = RecordingPlayback(track, bus.select(track, this)) { events += it.text }
    private var silent = false
    private var checking = {}
    private var starting = {}
    private var stopping = {}
    override var positionMs = 400L

    override fun play(fromMs: Long, untilMs: Long) {
        events += "$fromMs..<$untilMs"
        silent = false
        starting()
    }
    override fun seek(toMs: Long) = fail("unexpected seek")
    override fun fadeOut(durationMs: Long) { events += "fade $durationMs" }
    override fun pause() {
        events += "pause"
        stopping()
    }
    override fun confirmSilence(): Boolean {
        events += "confirm"
        checking()
        return silent
    }
    override fun release() {
        assertTrue(silent)
        events += "release"
    }

    @Test fun nextMarkIsExclusiveButDoesNotConfirmSilence() = restart("mark")
    @Test fun pendingFadeWaitsForAnExplicitSilentRetry() = restart("fade")
    @Test fun pauseDoesNotCertifyTheNextStart() = restart("pause")

    private fun restart(cut: String) {
        player.beginLine(0)
        val stale = player.hurryAction()
        val prefix = mutableListOf("200..<5000")
        when (cut) {
            "mark" -> {
                positionMs = 5200
                player.finishLine(0)
                prefix += "A"
            }
            "fade" -> {
                stale()
                prefix += listOf("fade 40", "A")
            }
            else -> {
                player.pause()
                prefix += "pause"
            }
        }
        if (cut == "pause") player.play() else player.beginLine(1)
        assertFalse(player.playing)
        assertEquals(if (cut == "pause") 400L else 5000L, player.positionMs)
        val idle = player.hurryAction()
        player.play()
        assertEquals(prefix + listOf("confirm", "confirm"), events)
        silent = true
        player.play()
        idle()
        stale()
        assertTrue(player.playing)
        val span = if (cut == "pause") "400..<5000" else "5000..<8000"
        assertEquals(prefix + listOf("confirm", "confirm", "confirm", span), events)
    }

    @Test fun losingFocusDuringConfirmationCancelsOnlyThisStart() {
        player.beginLine(0)
        player.hurry()
        silent = true
        checking = {
            bus.focus(false)
            bus.focus(true)
            player.play()
            player.hurry()
            checking = {}
        }
        player.beginLine(1)
        assertFalse(player.playing)
        player.play()
        assertTrue(player.playing)
        assertEquals(listOf("200..<5000", "fade 40", "A", "confirm", "confirm", "5000..<8000"), events)
    }

    @Test fun lostConfirmationDuringWithdrawalCannotReopenOrRelease() {
        player.beginLine(0)
        player.hurry()
        val lost = IllegalStateException("lost confirmation")
        checking = {
            bus.withdraw()
            throw lost
        }
        assertSame(lost, assertFailsWith<IllegalStateException> { player.beginLine(1) })
        assertTrue(player.isClosed)
        repeat(2) {
            bus.withdraw()
            player.play()
            player.close()
            assertFailsWith<IllegalStateException> { bus.select(track, object : RecordingPlayback.VoiceClip by this {}) }
        }
        assertEquals(listOf("200..<5000", "fade 40", "A", "confirm"), events)
    }

    @Test fun failedStartAfterDrainSurvivesAThrowingStop() {
        player.beginLine(0)
        player.hurry()
        silent = true
        val start = IllegalStateException("lost start")
        val stop = IllegalStateException("lost stop")
        starting = { throw start }
        stopping = { throw stop }
        assertSame(start, assertFailsWith<IllegalStateException> { player.beginLine(1) })
        assertSame(stop, start.suppressed.single())
        player.play()
        player.close()
        bus.withdraw()
        assertEquals(listOf("200..<5000", "fade 40", "A", "confirm", "5000..<8000", "pause"), events)
    }
}
