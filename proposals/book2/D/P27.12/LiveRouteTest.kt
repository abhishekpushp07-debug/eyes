package review.d1

import kotlin.test.*
import studio.apps.recorder.RecorderPlugin
import studio.apps.recorder.live.LiveRecording
import studio.apps.recorder.live.StopControl.Feedback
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

    @Test fun switchingEqualTakesDuringSpeakerDeliveryRetiresOnlyTheOldFrame() {
        val thread = ThreadId("take")
        val guest = ContactId("guest")
        val existing = RecordingRow(119, guest, "Green", false)
        val line = existing.copy(offsetMs = 1_761, text = "Blue")
        var selected: LiveRecording.Frame? = null
        val old = LiveRecording(thread, { selected }) { fail("retired stop") }
        val live = LiveRecording(thread, { selected }) { fail("unexpected stop") }
        fun begin(owner: RecorderSelector): RecorderSelector.Take {
            val take = assertNotNull(owner.start(thread, "Room"))
            assertTrue(owner.notice(take, 0, ThreadId("hall"), 119))
            assertTrue(owner.reveal(take, 1, existing.copy()))
            return take
        }
        fun frame(view: LiveRecording, owner: RecorderSelector) = view.Frame(
            owner.recorder as RecorderState.Live, owner.recordingRows(thread),
            Hand.AWAITING_RECORDER_STOP, 0, line.offsetMs, 800,
        )
        val owner = RecorderSelector()
        val take = begin(owner)
        val fresh = frame(live, owner)
        val prior = RecorderSelector { state, _ ->
            if (state is RecorderState.Live && state.speaking == guest) selected = fresh
        }
        val previous = begin(prior)
        val before = frame(old, prior)
        assertEquals(before.state, fresh.state)
        assertEquals(before.rows, fresh.rows)
        assertNotSame(before.rows, fresh.rows)
        selected = before
        val queued = { old.stop.press(before) }
        assertNull(old.speaking(before, guest, line.copy(text = "Old"), 0, 800) {
            assertTrue(prior.speaking(previous, guest, it))
            prior.recorder as RecorderState.Live
        })
        assertSame(fresh, live.frame())
        selected = before
        assertNull(old.frame())
        assertNull(old.timeMs(before, 800))
        assertEquals(Feedback.IGNORED, queued())
        assertNull(old.speaking(before, guest, line, 0, 800) { fail("replayed speaker") })
        selected = fresh
        val current = assertNotNull(live.speaking(fresh, guest, line, 0, 800) {
            assertTrue(owner.speaking(take, guest, it))
            owner.recorder as RecorderState.Live
        })
        selected = current
        assertEquals(prior.recorder, current.state)
        assertNotSame(prior.recorder, current.state)
        assertFalse(owner.reveal(take, 2, line.copy(text = "Old"), prior.recorder))
        assertSame(line, live.frame()?.caption)
        assertEquals(940L, live.timeMs(current, 400))
        assertTrue(owner.notice(take, 2, ThreadId("hall"), 119))
        val afterNotice = assertIs<RecorderState.Live>(owner.recorder)
        assertEquals(current.state, afterNotice)
        assertFalse(owner.reveal(take, 3, line, current.state))
        val resumed = live.Frame(afterNotice, owner.recordingRows(thread), current.hand,
            current.startedMs, line.offsetMs, current.durationMs, line)
        selected = resumed
        assertNull(live.timeMs(current, 800))
        assertEquals(940L, live.timeMs(resumed, 400))
        assertTrue(owner.reveal(take, 3, line, resumed.state))
        assertFalse(owner.reveal(take, 4, line, resumed.state))
        selected = frame(live, owner)
        val done = assertNotNull(live.frame())
        assertNull(done.caption)
        assertEquals(1_761L, live.timeMs(done, 800))
        assertEquals(before.rows + RecordingRow.notification(119) + line, done.rows)
        assertEquals(before.rows, prior.recordingRows(thread))
        assertEquals(Feedback.IGNORED, queued())
    }

    @Test fun lostReplyDuringSameTakeSelectionKeepsOnlyThePublishedLineAndClock() {
        val thread = ThreadId("take")
        val guest = ContactId("guest")
        val line = RecordingRow(1_761, guest, "Blue", false)
        var selected: LiveRecording.Frame? = null
        val acts = mutableListOf<LiveRecording.Frame>()
        val live = LiveRecording(thread, { selected }, acts::add)
        lateinit var before: LiveRecording.Frame
        lateinit var issued: LiveRecording.Frame
        lateinit var owner: RecorderSelector
        owner = RecorderSelector { state, _ ->
            if (state is RecorderState.Live && state.speaking == guest) {
                issued = live.Frame(state, owner.recordingRows(thread), before.hand, 0, line.offsetMs, 800, line)
                selected = null
                assertNull(live.frame())
                selected = issued
                assertEquals(Feedback.IGNORED, live.stop.press(issued))
                assertNull(live.timeMs(before, 800))
                error("speaker reply lost")
            }
        }
        val take = assertNotNull(owner.start(thread, "Room"))
        assertTrue(owner.notice(take, 0, ThreadId("hall"), 119))
        before = live.Frame(owner.recorder as RecorderState.Live, owner.recordingRows(thread),
            Hand.AWAITING_RECORDER_STOP, 0, line.offsetMs, 800)
        selected = before
        assertEquals(940L, live.timeMs(before, 400))
        val queued = { live.stop.press(before) }
        val failure = assertFailsWith<IllegalStateException> {
            live.speaking(before, guest, line, 0, 800) {
                owner.speaking(take, guest, it)
                fail("expected loss")
            }
        }
        assertEquals("speaker reply lost", failure.message)
        assertSame(issued.state, owner.recorder)
        selected = before
        assertNull(live.timeMs(before, 800))
        assertEquals(Feedback.IGNORED, queued())
        assertNull(live.speaking(before, guest, line, 0, 800) { fail("retired speech") })
        assertFalse(owner.reveal(take, 1, line, before.state))
        selected = issued
        assertSame(line, live.frame()?.caption)
        assertEquals(940L, live.timeMs(issued, 200))
        assertEquals(1_350L, live.timeMs(issued, 600))
        assertEquals(listOf(RecordingRow.notification(119)), issued.rows)
        assertTrue(owner.reveal(take, 1, line, issued.state))
        assertFalse(owner.reveal(take, 2, line, issued.state))
        val last = live.Frame(owner.recorder as RecorderState.Live, owner.recordingRows(thread), issued.hand, 800)
        selected = last
        assertEquals(1_761L, live.timeMs(last, 800))
        assertEquals(issued.rows + line, last.rows)
        assertEquals(Feedback.IGNORED, live.stop.press(issued))
        assertEquals(Feedback.ACT, live.stop.press(last))
        assertEquals(Feedback.IGNORED, queued())
        assertEquals(listOf(last), acts)
    }

    private enum class Focus { ORIGINAL, ABSENT, FOREIGN }

    @Test fun restoredOldFocusCannotOverwriteTheIssuedCaptionButLaterFocusLossRetiresIt() =
        committedPreview(Focus.ORIGINAL)

    @Test fun missingReplyAfterSwitchingTakesRequiresFreshApprovalBeforeTheTiedNotice() =
        committedPreview(Focus.FOREIGN)

    @Test fun throwingDeliveryAfterLosingFocusRequiresFreshApprovalBeforeTheTiedNotice() =
        committedPreview(Focus.ABSENT)

    private fun committedPreview(focus: Focus) {
        val thread = ThreadId("take")
        val hall = ThreadId("hall")
        val guest = ContactId("guest")
        val line = RecordingRow(1_761, guest, "Blue", false)
        var selected: LiveRecording.Frame? = null
        val acts = mutableListOf<LiveRecording.Frame>()
        val live = LiveRecording(thread, { selected }, acts::add)
        val other = LiveRecording(thread, { selected }) { fail("foreign stop") }
        val loss = IllegalStateException("speaker reply lost")
        lateinit var before: LiveRecording.Frame
        lateinit var issued: LiveRecording.Frame
        lateinit var owner: RecorderSelector
        owner = RecorderSelector { state, changed ->
            if (changed == null && state is RecorderState.Live && state.speaking == guest) {
                issued = live.Frame(state, owner.recordingRows(thread), Hand.NUDGED_RECORDER_STOP,
                    100, line.offsetMs, 800, line)
                selected = issued
                assertFalse(live.stop.takePulse(issued))
                selected = when (focus) {
                    Focus.ORIGINAL -> before
                    Focus.ABSENT -> null
                    Focus.FOREIGN -> other.Frame(state.copy(), issued.rows, issued.hand, 100, line.offsetMs, 800, line)
                }
                if (focus == Focus.ABSENT) throw loss
            }
        }
        val take = assertNotNull(owner.start(thread, "Room"))
        assertTrue(owner.notice(take, 0, hall, 119))
        before = live.Frame(owner.recorder as RecorderState.Live, owner.recordingRows(thread),
            Hand.AWAITING_RECORDER_STOP, 100, line.offsetMs, 800)
        selected = before
        assertEquals(940L, live.timeMs(before, 500))
        fun publish() = live.speaking(before, guest, line, 100, 800) {
            assertTrue(owner.speaking(take, guest, it))
            if (focus == Focus.FOREIGN) null else owner.recorder as RecorderState.Live
        }
        if (focus == Focus.ABSENT) assertSame(loss, assertFailsWith<IllegalStateException> { publish() })
        else assertNull(publish())
        assertSame(issued.state, owner.recorder)
        assertSame(issued.rows, owner.recordingRows(thread))
        if (focus == Focus.ORIGINAL) {
            assertNull(live.frame())
            selected = issued
            assertSame(issued, live.frame())
            assertSame(line, issued.caption)
            assertEquals(940L, live.timeMs(issued, 300))
            selected = null
            assertNull(live.frame())
        }
        for (stale in listOf(issued, before)) {
            selected = stale
            assertEquals(Feedback.IGNORED, live.stop.press(stale))
            assertFalse(live.stop.takePulse(stale))
            assertNull(live.timeMs(stale, 900))
        }
        assertTrue(owner.notice(take, 1, hall, 119))
        assertFalse(owner.speaking(take, null, issued.state))
        assertFalse(owner.reveal(take, 2, line, issued.state))
        val fresh = live.Frame(owner.recorder as RecorderState.Live, owner.recordingRows(thread),
            issued.hand, issued.startedMs, line.offsetMs, issued.durationMs, line)
        selected = fresh
        assertEquals(940L, live.timeMs(fresh, 300))
        assertEquals(1_350L, live.timeMs(fresh, 700))
        assertTrue(live.stop.takePulse(fresh))
        assertTrue(owner.reveal(take, 2, line, fresh.state))
        assertFalse(owner.reveal(take, 3, line, fresh.state))
        val last = live.Frame(owner.recorder as RecorderState.Live, owner.recordingRows(thread), fresh.hand, 900)
        selected = last
        assertEquals(listOf(RecordingRow.notification(119), RecordingRow.notification(119), line), last.rows)
        assertEquals(1_761L, live.timeMs(last, 900))
        assertFalse(live.stop.takePulse(last))
        assertEquals(Feedback.ACT, live.stop.press(last))
        assertEquals(Feedback.IGNORED, live.stop.press(last))
        assertEquals(listOf(last), acts)
    }

    private enum class NoticeFocus { RETAINED, ABSENT, FOREIGN, UNREADABLE }

    @Test fun lostNoticeReplyKeepsTheSelectedCaptionAndItsOriginalInterval() = noticeDraw(NoticeFocus.RETAINED)

    @Test fun missingFocusDuringQueuedDrawRetiresTheTiedNoticeFrame() = noticeDraw(NoticeFocus.ABSENT)

    @Test fun foreignFocusDuringQueuedDrawRetiresOnlyTheTiedNoticeFrame() = noticeDraw(NoticeFocus.FOREIGN)

    @Test fun unreadableFocusDuringQueuedDrawRetiresTheTiedNoticeFrame() = noticeDraw(NoticeFocus.UNREADABLE)

    private fun noticeDraw(focus: NoticeFocus) {
        val thread = ThreadId("take")
        val hall = ThreadId("hall")
        val guest = ContactId("guest")
        val line = RecordingRow(1_761, guest, "Blue", false)
        val loss = IllegalStateException("notice reply lost")
        val unreadable = IllegalArgumentException("selection unavailable")
        val acts = mutableListOf<LiveRecording.Frame>()
        var selected: LiveRecording.Frame? = null
        var readable = true
        val live = LiveRecording(thread, { if (readable) selected else throw unreadable }, acts::add)
        val other = LiveRecording(thread, { selected }) { fail("foreign stop") }
        lateinit var owner: RecorderSelector
        lateinit var preview: LiveRecording.Frame
        lateinit var issued: LiveRecording.Frame
        lateinit var draw: () -> Long?
        fun bind(state: RecorderState.Live) = live.Frame(state, owner.recordingRows(thread), preview.hand,
            preview.startedMs, line.offsetMs, preview.durationMs, line)
        owner = RecorderSelector { state, changed ->
            if (changed != null && state is RecorderState.Live && state.speaking == guest) {
                issued = bind(state)
                selected = when (focus) {
                    NoticeFocus.ABSENT -> null
                    NoticeFocus.FOREIGN -> other.Frame(state.copy(), issued.rows, issued.hand,
                        issued.startedMs, line.offsetMs, issued.durationMs, line)
                    else -> issued
                }
                if (focus == NoticeFocus.UNREADABLE) {
                    readable = false
                    assertSame(unreadable, assertFailsWith<IllegalArgumentException> { draw() })
                    readable = true
                } else assertNull(draw())
                throw loss
            }
        }
        val take = assertNotNull(owner.start(thread, "Room"))
        assertTrue(owner.notice(take, 0, hall, 119))
        val start = live.Frame(owner.recorder as RecorderState.Live, owner.recordingRows(thread),
            Hand.NUDGED_RECORDER_STOP, 100, line.offsetMs, 800)
        selected = start
        preview = assertNotNull(live.speaking(start, guest, line, 100, 800) {
            assertTrue(owner.speaking(take, guest, it))
            owner.recorder as RecorderState.Live
        })
        selected = preview
        assertEquals(940L, live.timeMs(preview, 500))
        draw = { live.timeMs(preview, 900) }
        val queued = { live.stop.press(preview) }
        assertSame(loss, assertFailsWith<IllegalStateException> { owner.notice(take, 1, hall, 119) })
        assertSame(issued.state, owner.recorder)
        assertSame(issued.rows, owner.recordingRows(thread))
        assertEquals(preview.state, issued.state)
        assertNotSame(preview.state, issued.state)
        assertFalse(owner.notice(take, 1, hall, 119))
        assertFalse(owner.reveal(take, 2, line, preview.state))
        if (focus == NoticeFocus.FOREIGN) assertSame(selected, other.frame())
        if (focus != NoticeFocus.RETAINED) {
            selected = issued
            assertEquals(Feedback.IGNORED, live.stop.press(issued))
            assertFalse(live.stop.takePulse(issued))
            assertNull(live.timeMs(issued, 900))
            selected = bind(owner.recorder as RecorderState.Live)
        } else assertSame(issued, live.frame())
        val fresh = assertNotNull(live.frame())
        assertSame(line, fresh.caption)
        assertEquals(Feedback.IGNORED, queued())
        assertEquals(940L, live.timeMs(fresh, 300))
        assertEquals(1_350L, live.timeMs(fresh, 700))
        assertTrue(live.stop.takePulse(fresh))
        assertTrue(owner.reveal(take, 2, line, fresh.state))
        assertFalse(owner.reveal(take, 3, line, fresh.state))
        val done = live.Frame(owner.recorder as RecorderState.Live, owner.recordingRows(thread), fresh.hand, 900)
        selected = done
        assertEquals(listOf(RecordingRow.notification(119), RecordingRow.notification(119), line), done.rows)
        assertEquals(1_761L, live.timeMs(done, 900))
        assertFalse(live.stop.takePulse(done))
        assertEquals(Feedback.ACT, live.stop.press(done))
        assertEquals(Feedback.IGNORED, live.stop.press(done))
        assertEquals(listOf(done), acts)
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
