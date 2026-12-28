package studio.apps.recorder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Occurrence

class QueuedHurryTest {
    @Test fun earlierControlCannotCutTheNextLine() {
        val events = mutableListOf<String>()
        val voice = object : RecordingPlayback.VoiceClip {
            override var positionMs = 0L
            override fun play(fromMs: Long, untilMs: Long) { positionMs = fromMs }
            override fun seek(toMs: Long) { error("unexpected seek") }
            override fun pause() { events += "pause" }
            override fun release() { events += "release" }
            override fun fadeOut(durationMs: Long) { events += "fade" }
        }
        val lines = listOf(Caption(0, "A"), Caption(100, "B"))
        val live = RecordingPlayback(lines, 200, Occurrence(voice)) { events += it.text }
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
            override fun release() { events += "release" }
        }
        live = RecordingPlayback(listOf(Caption(0, "A")), 100, Occurrence(clip)) { events += it.text }
        live.beginLine(0)
        live.hurry()
        live.close()
        assertEquals(listOf("start", "fade", "release"), events)
    }
}
