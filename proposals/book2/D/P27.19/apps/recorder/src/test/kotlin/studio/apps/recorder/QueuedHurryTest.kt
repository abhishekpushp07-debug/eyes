package studio.apps.recorder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Selection
import studio.apps.recorder.play.RecordingPlayback.Track

class QueuedHurryTest {
    @Test fun earlierControlCannotCutTheNextLine() {
        val events = mutableListOf<String>()
        val voice = object : RecordingPlayback.VoiceClip {
            override var positionMs = 0L
            override fun play(fromMs: Long, untilMs: Long) { positionMs = fromMs }
            override fun seek(toMs: Long) { error("unexpected seek") }
            override fun pause() { events += "pause" }
            override fun confirmSilence() = true
            override fun release() { events += "release" }
            override fun fadeOut(durationMs: Long) { events += "fade" }
        }
        val lines = listOf(Caption(0, "A"), Caption(100, "B"))
        val track = Track(lines, 200)
        val live = RecordingPlayback(track, Selection().apply { focus(true) }.select(track, voice)) { events += it.text }
        val idle = live.hurryAction()
        live.beginLine(0)
        val old = live.hurryAction()
        voice.positionMs = 100
        live.finishLine(0)
        live.beginLine(1)
        idle()
        old()
        assertTrue(live.playing)
        assertEquals(listOf("A"), events)
        val current = live.hurryAction()
        current()
        current()
        assertEquals(listOf("A", "fade", "B"), events)
    }

    @Test fun nestedCompletionAndCloseDuringFadeCannotPublishOrReleaseTwice() {
        val events = mutableListOf<String>()
        lateinit var live: RecordingPlayback
        val clip = object : RecordingPlayback.VoiceClip {
            override val positionMs: Long
                get() {
                    live.finishLine(0)
                    return 10L
                }
            override fun play(fromMs: Long, untilMs: Long) { events += "start" }
            override fun seek(toMs: Long) { error("unexpected seek") }
            override fun pause() { error("unexpected pause") }
            override fun fadeOut(durationMs: Long) {
                events += "fade"
                live.close()
            }
            override fun confirmSilence() = true
            override fun release() { events += "release" }
        }
        val track = Track(listOf(Caption(0, "A")), 100)
        live = RecordingPlayback(track, Selection().apply { focus(true) }.select(track, clip)) { events += it.text }
        live.beginLine(0)
        live.hurry()
        live.close()
        assertEquals(listOf("start", "fade", "release"), events)
    }
}
