package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Track

class SampleFadeTest {
    @Test fun lateRebindDuringPositionSampleCannotSurviveALostFade() {
        val track = Track(listOf(Caption(200, "A"), Caption(5000, "B")), 8000)
        val bus = RecordingPlayback.Selection().apply { focus(true) }
        val lost = IllegalStateException("lost fade")
        lateinit var player: RecordingPlayback
        var starts = 0
        var fades = 0
        var samples = 0
        val clip = object : RecordingPlayback.VoiceClip {
            override val positionMs: Long
                get() {
                    if (++samples == 1) player.beginLine(0)
                    return 400
                }
            override fun play(fromMs: Long, untilMs: Long) { starts++ }
            override fun pause() = fail("unexpected pause")
            override fun seek(toMs: Long) = fail("unexpected seek")
            override fun fadeOut(durationMs: Long) {
                assertEquals(40L, durationMs)
                fades++
                bus.focus(false)
                throw lost
            }
            override fun confirmSilence() = false
            override fun release() = fail("unconfirmed release")
        }
        player = RecordingPlayback(track, bus.select(track, clip)) { fail("stale reveal") }
        player.beginLine(0)
        val stale = player.hurryAction()
        assertSame(lost, assertFailsWith<IllegalStateException> { stale() })
        bus.focus(true)
        stale()
        player.play()
        assertEquals(1, starts, "late rebind replayed the unconfirmed handle")
        player.finishLine(0)
        assertFalse(player.playing)
        assertEquals(1, samples)
        assertEquals(1, fades)
        assertEquals(400L, player.positionMs)
        assertFailsWith<IllegalStateException> { bus.withdraw() }
        assertTrue(player.isClosed)
    }
}
