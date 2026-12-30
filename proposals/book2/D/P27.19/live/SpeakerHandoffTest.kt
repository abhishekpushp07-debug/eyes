package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.live.LiveRecording
import studio.apps.recorder.live.StopControl.Feedback
import studio.apps.recorder.live.StopControl.Hand
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Track
import studio.engine.query.RecordingRow
import studio.engine.session.RecorderSelector
import studio.engine.session.RecorderState
import studio.kernel.ContactId
import studio.kernel.ThreadId

class SpeakerHandoffTest {
    @Test fun refusalBeforeQueuedHurryLeavesOnlyTheNewTakePlayable() = handoff(false)

    @Test fun refusalInsideQueuedFadeCannotRevealOnTheOldTake() = handoff(true)

    @Test fun lateReplyDuringNewSpeakerSelectionCannotRestartExpiredTake() = handoff(true, lateReply = true)

    private fun handoff(duringFade: Boolean, lateReply: Boolean = false) {
        val lost = IllegalStateException("lost fade reply")
        lateinit var late: () -> Unit
        val thread = ThreadId("room")
        val contact = ContactId("guest")
        val line = RecordingRow(200, contact, "Blue", false)
        val track = Track(listOf(Caption(200, "Blue"), Caption(5000, "Green")), 8000)
        val bus = RecordingPlayback.Selection().apply { focus(true) }
        val events = mutableListOf<String>()
        var selected: LiveRecording.Frame? = null
        fun screen() = LiveRecording(thread, { selected }) { fail("stale stop") }
        fun begin(owner: RecorderSelector): RecorderSelector.Take {
            val take = assertNotNull(owner.start(thread, "Room"))
            assertTrue(owner.notice(take, 0, ThreadId("hall"), 119))
            return take
        }
        fun gap(view: LiveRecording, owner: RecorderSelector) = view.Frame(
            owner.recorder as RecorderState.Live, owner.recordingRows(thread), Hand.AWAITING_RECORDER_STOP, 0,
        )
        val previous = RecorderSelector()
        val oldTake = begin(previous)
        val old = screen()
        val owner = RecorderSelector()
        val take = begin(owner)
        val fresh = screen()
        val replacement = gap(fresh, owner)
        val before = gap(old, previous)
        selected = before
        val preview = assertNotNull(old.speaking(before, contact, line, 0, 800) {
            assertTrue(previous.speaking(oldTake, contact, it))
            previous.recorder as RecorderState.Live
        })
        selected = preview
        val draw = { old.timeMs(preview, 800) }
        fun refuse() {
            assertTrue(previous.speaking(oldTake, null, preview.state))
            val pending = gap(old, previous)
            selected = pending
            assertEquals(replacement.state, pending.state)
            assertNotSame(replacement.state, pending.state)
            assertEquals(replacement.rows, pending.rows)
            assertNotSame(replacement.rows, pending.rows)
            assertNull(old.speaking(pending, contact, line, 0, 800) { expected ->
                assertSame(expected, previous.recorder)
                assertFalse(previous.speaking(take, contact, expected))
                selected = replacement
                bus.focus(false)
                null
            })
            late = {
                assertNull(old.speaking(pending, contact, line, 0, 800) { fail("expired speaker retried") })
                assertNull(old.timeMs(preview, 800))
                assertEquals(Feedback.IGNORED, old.stop.press(pending))
            }
            assertSame(pending.state, previous.recorder)
            assertSame(pending.rows, previous.recordingRows(thread))
            selected = pending
            assertEquals(Feedback.IGNORED, old.stop.press(pending))
            assertNull(old.timeMs(pending, 800))
            assertNull(draw())
            selected = replacement
            assertSame(replacement, fresh.frame())
        }

        class Clip(val name: String) : RecordingPlayback.VoiceClip {
            var sounding = false
            override val positionMs = 250L
            override fun play(fromMs: Long, untilMs: Long) {
                events += "$name play $fromMs..<$untilMs"
                sounding = true
            }
            override fun seek(toMs: Long) = fail("unexpected seek")
            override fun pause() {
                events += "$name pause"
                sounding = false
            }
            override fun fadeOut(durationMs: Long) {
                events += "$name fade $durationMs"
                if (name == "old" && duringFade) refuse()
                sounding = false
                if (name == "old" && lateReply) throw lost
            }
            override fun confirmSilence() = !sounding
            override fun release() { events += "$name release" }
        }
        val prior = Clip("old")
        val retired = RecordingPlayback(track, bus.select(track, prior)) { fail("refused preview revealed") }
        retired.beginLine(0)
        val stale = retired.hurryAction()
        if (!duringFade) refuse()
        if (lateReply) assertSame(lost, assertFailsWith<IllegalStateException> { stale() }) else stale()
        assertFalse(prior.sounding)
        assertFalse(retired.playing)
        val authorized = assertNotNull(fresh.speaking(replacement, contact, line.copy(), 0, 800) {
            if (lateReply) {
                assertSame(it, owner.recorder)
                bus.focus(true)
                late()
                stale()
                retired.finishLine(0)
                retired.beginLine(0)
                assertFalse(prior.sounding)
                assertSame(it, owner.recorder)
                assertSame(replacement.rows, owner.recordingRows(thread))
                bus.focus(false)
            }
            assertTrue(owner.speaking(take, contact, it))
            owner.recorder as RecorderState.Live
        })
        selected = authorized
        assertEquals(preview.state, authorized.state)
        assertNotSame(preview.state, authorized.state)
        assertFalse(owner.reveal(take, 1, line, preview.state))
        val next = Clip("new")
        val current = RecordingPlayback(track, bus.select(track, next)) {
            val caption = assertNotNull(fresh.frame()?.caption)
            assertEquals(Caption(caption.offsetMs, caption.text), it)
            assertTrue(owner.reveal(take, 1, caption, authorized.state))
            events += "reveal"
        }
        assertTrue(retired.isClosed)
        current.beginLine(0)
        current.play()
        val early = current.hurryAction()
        bus.focus(true)
        assertFalse(current.playing)
        assertFalse(next.sounding)
        current.play()
        repeat(2) {
            assertNull(draw())
            stale()
            early()
            retired.finishLine(0)
            retired.play()
        }
        assertTrue(current.playing)
        assertTrue(next.sounding)
        assertSame(authorized, fresh.frame())
        val hurry = current.hurryAction()
        hurry()
        hurry()
        current.finishLine(0)
        assertFalse(owner.reveal(take, 2, line, authorized.state))
        assertSame(authorized.caption, owner.recordingRows(thread).last())
        assertEquals(listOf(RecordingRow.notification(119), line), owner.recordingRows(thread))
        assertSame(before.rows, previous.recordingRows(thread))
        bus.withdraw()
        val cut = if (duringFade) "old fade 40" else "old pause"
        assertEquals(listOf("old play 200..<5000", cut, "old release", "new play 200..<5000",
            "new fade 40", "reveal", "new release"), events)
    }
}
