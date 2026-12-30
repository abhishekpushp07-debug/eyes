package review.d1

import kotlin.test.*
import studio.apps.recorder.RecorderPlugin
import studio.apps.recorder.live.LiveRecording
import studio.apps.recorder.live.StopControl.Hand
import studio.engine.director.*
import studio.engine.query.RecordingRow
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
        val before = live.Frame(selector.recorder as RecorderState.Live, selector.recordingRows(thread), Hand.INERT, 0)
        frame = before
        val queue = SpeechReveal(thread, PacingMath(), Pace.NORMAL) { at, event ->
            when (event) {
                is SpeechReveal.Speaking -> {
                    val row = RecordingRow(line.offsetMs, line.contact, line.text, false)
                    frame = assertNotNull(live.speaking(before, event.contact, row, at, event.durationMs) { state ->
                        assertTrue(selector.speaking(take, event.contact, state))
                        selector.recorder as RecorderState.Live
                    })
                }
                is SpeechReveal.Revealed -> {
                    assertEquals(live.frame()?.caption, event.row)
                    assertTrue(selector.reveal(take, 1L, event.row))
                    frame = live.Frame(selector.recorder as RecorderState.Live, selector.recordingRows(thread),
                        Hand.INERT, at)
                }
                is SpeechReveal.ForeignNotice -> error("unexpected")
            }
        }
        queue.enqueue(line)
        val now = 400L
        queue.advanceTo(now)
        val mid = assertNotNull(live.frame())
        val visit = RecorderPlugin.Visit(title, mid.state, emptyList(), "Day")
        val plugin = assertNotNull(RecorderPlugin.forTitle(title, { visit }) { _, _ -> })
        val row = assertNotNull(plugin.home()).rows.single()
        assertEquals("00:03", row.time(assertNotNull(live.timeMs(mid, now))))
        val speech = assertNotNull(mid.caption)
        val speaking = SpeakingState(assertNotNull(mid.state.speaking), speech.text, speech.mine, mid.durationMs) {
            now - mid.startedMs
        }
        val captions = CaptionLayout(mid.rows, speaking, { "Speaker" }, "Notice")
        var bars = 0
        val end = captions.drawLast(false) { _, _, _ -> bars++ }
        assertEquals("blue", captions.lines.single().text.take(end))
        assertEquals(7, bars)
        queue.hurry()
        assertNull(live.timeMs(mid, now))
        val last = assertNotNull(live.frame())
        assertEquals(6_000L, live.timeMs(last, now))
        assertNull(last.caption)
        assertEquals(line.text, last.rows.single().text)
        assertTrue(selector.stop(take))
        frame = null
        assertNull(live.frame())
        assertFalse(live.stop.enabled(last))
    }

    @Test fun lateSpeechFromThePriorTakeCannotChangeTheSelectedCaptionOrWrittenTime() {
        val thread = ThreadId("take")
        val hall = ThreadId("hall")
        val old = ContactId("old")
        val guest = ContactId("guest")
        var selected: LiveRecording.Frame? = null
        fun screen() = LiveRecording(thread, { selected }) { error("unexpected stop") }
        fun begin(owner: RecorderSelector, view: LiveRecording): RecorderSelector.Take {
            val take = assertNotNull(owner.start(thread, "Room"))
            assertTrue(owner.notice(take, 0, hall, 119))
            selected = view.Frame(owner.recorder as RecorderState.Live, owner.recordingRows(thread), Hand.INERT, 0)
            return take
        }
        val prior = RecorderSelector()
        val previous = screen()
        val stale = begin(prior, previous)
        val earlier = assertNotNull(previous.frame())
        val late = SpeechReveal.Line(old, "Stone wall", SpeechProfile(), 1_761)
        lateinit var delayed: () -> Unit
        SpeechReveal(thread, PacingMath(), Pace.NORMAL) { at, event ->
            val voice = assertIs<SpeechReveal.Speaking>(event)
            val row = RecordingRow(late.offsetMs, late.contact, late.text, false)
            delayed = {
                assertNull(previous.speaking(earlier, voice.contact, row, at, voice.durationMs) {
                    fail("prior callback reached publication")
                })
            }
        }.enqueue(late)

        val owner = RecorderSelector()
        val current = screen()
        val take = begin(owner, current)
        val before = assertNotNull(current.frame())
        assertEquals(earlier.state, before.state)
        assertNotSame(earlier.state, before.state)
        val row = RecordingRow(1_761, guest, "Amber sky", false)
        delayed()
        assertFalse(owner.speaking(stale, old, earlier.state))
        assertFalse(owner.speaking(take, old, earlier.state))
        assertNull(current.speaking(before, old, row, 0, 800) { fail("wrong contact") })
        val mid = assertNotNull(current.speaking(before, guest, row, 0, 800) { state ->
            assertTrue(owner.speaking(take, guest, state))
            owner.recorder as RecorderState.Live
        })
        selected = mid
        delayed()
        assertNull(current.speaking(earlier, old, row.copy(speaker = old), 0, 800) { fail("old frame") })
        assertSame(mid, current.frame())
        assertEquals(guest, mid.state.speaking)
        assertSame(row, mid.caption)
        assertEquals(listOf(RecordingRow.notification(119)), mid.rows)
        assertEquals(940L, current.timeMs(mid, 400))
        assertFalse(owner.speaking(take, null, earlier.state))
        assertTrue(owner.reveal(take, 1, row))
        selected = current.Frame(owner.recorder as RecorderState.Live, owner.recordingRows(thread), Hand.INERT, 800)
        delayed()
        assertNull(current.timeMs(mid, 800))
        val last = assertNotNull(current.frame())
        assertEquals(1_761L, current.timeMs(last, 80_000))
        assertEquals(row, last.rows.last())
        assertNull(last.caption)
        assertNull(last.state.speaking)
        assertSame(earlier.state, prior.recorder)
    }

    @Test fun anEqualGapCannotReopenSpeechOrClearANewPlayerLine() {
        val thread = ThreadId("take")
        val owner = RecorderSelector()
        val take = assertNotNull(owner.start(thread, "Desk"))
        val me = ContactId("me")
        val first = owner.recorder
        assertTrue(owner.speaking(take, me, first))
        val speaking = owner.recorder
        assertTrue(owner.speaking(take, null, speaking))
        val gap = assertIs<RecorderState.Live>(owner.recorder)
        assertEquals(first, gap)
        assertFalse(owner.speaking(take, me, first))
        val line = SpeechReveal.Line(me, "I agree", SpeechProfile(), 0, mine = true)
        val mine = RecordingRow(0, null, line.text, true)
        var frame: LiveRecording.Frame? = null
        val live = LiveRecording(thread, { frame }) { fail("stop") }
        val before = live.Frame(gap, owner.recordingRows(thread), Hand.INERT, 0)
        frame = before
        val queue = SpeechReveal(thread, PacingMath(), Pace.NORMAL) { at, event ->
            when (event) {
                is SpeechReveal.Speaking -> {
                    val other = ContactId("other")
                    assertNull(live.speaking(before, other, mine, at, event.durationMs, me) { fail("foreign") })
                    frame = assertNotNull(live.speaking(before, event.contact, mine, at, event.durationMs, me) {
                        assertTrue(owner.speaking(take, event.contact, it))
                        owner.recorder as RecorderState.Live
                    })
                }
                is SpeechReveal.Revealed -> {
                    assertEquals(live.frame()?.caption, event.row)
                    assertTrue(owner.reveal(take, 0, event.row))
                    frame = live.Frame(owner.recorder as RecorderState.Live, owner.recordingRows(thread), Hand.INERT, at)
                }
                is SpeechReveal.ForeignNotice -> fail("notice")
            }
        }
        queue.enqueue(line)
        assertSame(gap, owner.recorder)
        queue.tap()
        assertEquals(speaking, owner.recorder)
        assertFalse(owner.speaking(take, null, speaking))
        assertFalse(owner.reveal(take, 0, RecordingRow(0, me, line.text, true)))
        queue.hurry()
        assertEquals(listOf(mine), owner.recordingRows(thread))
        assertEquals(gap, owner.recorder)
        assertFalse(owner.speaking(take, me, gap))
    }
}
