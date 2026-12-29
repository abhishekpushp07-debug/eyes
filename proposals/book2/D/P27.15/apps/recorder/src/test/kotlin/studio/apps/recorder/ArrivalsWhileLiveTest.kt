package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.live.ArrivalsWhileLive
import studio.apps.recorder.live.LiveRecording
import studio.apps.recorder.live.StopControl.Hand
import studio.engine.director.*
import studio.engine.session.RecorderSelector
import studio.engine.session.RecorderState
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.SpeechProfile
import studio.ui.phone.shell.RecordingBar
import studio.ui.phone.speech.CaptionLayout

class ArrivalsWhileLiveTest {
    private val room = ThreadId("take")
    private val group = ThreadId("group")
    private val selector = RecorderSelector()
    private val take = assertNotNull(selector.start(room, "Room"))
    private var current: LiveRecording.Frame? = null
    private val live = LiveRecording(room, { current }) { error("stop") }
    private val banners = mutableListOf<ThreadId>()
    private val rows get() = selector.recordingRows(room)
    private val frame get() = assertNotNull(live.frame())

    private fun refresh(start: Long = 0, end: Long = 0, duration: Long = 0) {
        val state = selector.recorder as RecorderState.Live
        current = live.Frame(state, rows, Hand.INERT, start, maxOf(end, state.elapsedMs), duration)
    }

    private fun handler(show: (ThreadId) -> Unit = { banners.add(it) }) =
        ArrivalsWhileLive(live, { seq, context, offset ->
            selector.notice(take, seq, context, offset).also { if (it) refresh() }
        }, show)

    @Test fun foreignDocumentThenSpeechWithoutLeaving() {
        refresh()
        val arrivals = handler()
        val speaker = ContactId("speaker")
        val queue = SpeechReveal(room, PacingMath(), Pace.NORMAL) { _, event ->
            when (event) {
                is SpeechReveal.ForeignNotice -> assertTrue(arrivals.notice(frame, 1, event.context, event.offsetMs))
                is SpeechReveal.Speaking -> assertTrue(selector.speaking(take, event.contact))
                is SpeechReveal.Revealed -> assertTrue(selector.reveal(take, 2, event.row))
            }
            refresh()
        }
        queue.enqueue(SpeechReveal.ForeignNotice(group, 500))
        assertEquals(listOf(group), banners)
        assertTrue(rows.single().isNotification)
        assertEquals(500L, rows.single().offsetMs)
        assertTrue(arrivals.canStartLine(frame, room, room))
        queue.enqueue(SpeechReveal.Line(speaker, "blue", SpeechProfile(), 900))
        queue.advanceTo(400)
        assertEquals(listOf("Notice", "blue"), CaptionLayout(rows, null, { "Name" }, "Notice").lines.map { it.text })
    }

    @Test fun focusWaitLeavesOneSharedClockForTheBarAndReturn() {
        refresh(0, 6000, 6000)
        val arrivals = handler()
        assertFalse(arrivals.canStartLine(frame, group, room))
        assertTrue(arrivals.canStartLine(frame, group, group))
        assertFalse(arrivals.canStartLine(frame, room, group))
        val visit = RecordingBar.Visit(selector.recorder, RecordingBar.Surface.OTHER)
        var focus = group
        val bar = RecordingBar({ visit }) { focus = it }
        val strip = assertNotNull(bar.indicator(visit, live.timeMs(frame, 3000))?.strip)
        assertEquals(3000L, strip.elapsedMs)
        assertTrue(strip.tap())
        assertTrue(arrivals.canStartLine(frame, room, focus))
        assertEquals(4000L, live.timeMs(frame, 4000))
        assertTrue(rows.isEmpty())
    }

    @Test fun staleSameContextAndDuplicateNoticesCannotChangeSpeakerOrReplay() {
        assertTrue(selector.speaking(take, ContactId("speaker")))
        refresh()
        val original = frame
        val arrivals = handler()
        assertFalse(arrivals.notice(frame, 0, room, 0))
        assertTrue(arrivals.notice(frame, 0, group, 200))
        assertFalse(arrivals.notice(original, 1, group, 200))
        assertFalse(arrivals.notice(frame, 0, group, 200))
        assertFalse(arrivals.notice(frame, 1, group, 199))
        assertEquals(original.state.speaking, frame.state.speaking)
        assertEquals("", rows.single().text)
        assertEquals(listOf(group), banners)
    }

    @Test fun nestedOrUncertainBannerDoesNotRepeatCommittedMarker() {
        refresh()
        lateinit var arrivals: ArrivalsWhileLive
        arrivals = handler {
            assertTrue(rows.single().isNotification)
            assertFalse(arrivals.notice(frame, 2, group, 0))
            error("lost acknowledgement")
        }
        assertFailsWith<IllegalStateException> { arrivals.notice(frame, 1, group, 0) }
        assertFalse(arrivals.notice(frame, 1, group, 0))
        assertEquals(1, rows.size)
    }
}
