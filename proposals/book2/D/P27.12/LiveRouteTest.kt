package review.d1

import kotlin.test.*
import studio.apps.recorder.RecorderPlugin
import studio.apps.recorder.live.LiveRecording
import studio.apps.recorder.live.StopControl.Hand
import studio.engine.director.*
import studio.engine.session.RecorderSelector
import studio.engine.session.RecorderState
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.SpeechProfile
import studio.ui.phone.speech.CaptionLayout
import studio.ui.phone.speech.SpeakingState

class LiveRouteTest {
    @Test fun listAndCaptionShareTheRecordingClockUntilAnUnboundStoryStop() {
        val thread = ThreadId("take")
        val selector = RecorderSelector()
        val take = assertNotNull(selector.start(thread, "Room"))
        val title = RecorderPlugin.Title("Recorder", "icon", "Empty")
        val line = SpeechReveal.Line(ContactId("speaker"), "blue green", SpeechProfile(), 6_000)
        var frame: LiveRecording.Frame? = null
        val live = LiveRecording(thread, { frame }) { error("unbound stop") }
        var now = 0L
        var speaking: SpeakingState? = null
        val queue = SpeechReveal(thread, PacingMath(), Pace.NORMAL) { at, event ->
            when (event) {
                is SpeechReveal.Speaking -> {
                    assertTrue(selector.speaking(take, event.contact))
                    speaking = SpeakingState(event.contact, line.text, false, event.durationMs) { now - at }
                }
                is SpeechReveal.Revealed -> {
                    assertTrue(selector.reveal(take, 1L, event.row))
                    speaking = null
                }
                is SpeechReveal.ForeignNotice -> error("unexpected")
            }
            frame = live.Frame(selector.recorder as RecorderState.Live, selector.recordingRows(thread),
                Hand.INERT, at, line.offsetMs, speaking?.durationMs ?: 0L)
        }
        queue.enqueue(line)
        now = 400L
        queue.advanceTo(now)
        val mid = assertNotNull(live.frame())
        val visit = RecorderPlugin.Visit(title, mid.state, emptyList(), "Day")
        val plugin = assertNotNull(RecorderPlugin.forTitle(title, { visit }) { _, _ -> })
        val row = assertNotNull(plugin.home()).rows.single()
        assertEquals("00:03", row.time(assertNotNull(live.timeMs(mid, now))))
        val captions = CaptionLayout(mid.rows, speaking, { "Speaker" }, "Notice")
        var bars = 0
        val end = captions.drawLast(false) { _, _, _ -> bars++ }
        assertEquals("blue", captions.lines.single().text.take(end))
        assertEquals(7, bars)
        queue.hurry()
        assertNull(live.timeMs(mid, now))
        val last = assertNotNull(live.frame())
        assertEquals(6_000L, live.timeMs(last, now))
        assertEquals(line.text, last.rows.single().text)
        assertTrue(selector.stop(take))
        frame = null
        assertNull(live.frame())
        assertFalse(live.stop.enabled(last))
    }
}
