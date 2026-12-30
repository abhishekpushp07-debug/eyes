package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.live.LiveRecording
import studio.apps.recorder.live.StopControl.Feedback.*
import studio.apps.recorder.live.StopControl.Hand
import studio.engine.query.RecordingRow
import studio.engine.session.RecorderState
import studio.kernel.ContactId
import studio.kernel.ThreadId

class LiveRecordingTest {
    private val thread = ThreadId("room")
    private val state = RecorderState.Live(thread, "Room", 0L, null)
    private var selected: LiveRecording.Frame? = null
    private var acts = 0
    private val take = LiveRecording(thread, { selected }) { acts++ }
    private val stop = take.stop
    private fun show(hand: Hand) = take.Frame(state, emptyList(), hand, 0).also { selected = it }

    @Test fun earlyShakeAndOneActOnlyOnTheAwaitingFrame() {
        val early = show(Hand.INERT)
        assertFalse(stop.enabled(early))
        assertEquals(SHAKE, stop.press(early))
        val ready = show(Hand.AWAITING_RECORDER_STOP)
        assertEquals(IGNORED, stop.press(early))
        assertEquals(0, acts)
        assertTrue(stop.enabled(ready))
        assertEquals(ACT, stop.press(ready))
        assertEquals(IGNORED, stop.press(ready))
        assertEquals(IGNORED, stop.press(show(Hand.AWAITING_RECORDER_STOP)))
        assertEquals(1, acts)
    }

    @Test fun nudgeIsOncePerTakeEvenAcrossPauseAndReopen() {
        val first = show(Hand.NUDGED_RECORDER_STOP)
        assertTrue(stop.takePulse(first))
        assertFalse(stop.takePulse(first))
        assertEquals(IGNORED, stop.press(show(Hand.BLOCKED)))
        val second = show(Hand.NUDGED_RECORDER_STOP)
        assertFalse(stop.takePulse(second))
        assertEquals(IGNORED, stop.press(first))
        selected = null
        assertEquals(IGNORED, stop.press(second))
        assertEquals(0, acts)
    }

    @Test fun identicalThreadAndLabelCannotTransferAuthority() {
        val old = show(Hand.AWAITING_RECORDER_STOP)
        val other = LiveRecording(thread, { selected }) { error("foreign grant") }
        val fresh = other.Frame(state, emptyList(), old.hand, 0)
        selected = fresh
        assertNull(take.frame())
        assertEquals(IGNORED, stop.press(old))
        assertEquals(IGNORED, stop.press(fresh))
        assertEquals(IGNORED, other.stop.press(old))
        assertEquals(0, acts)
    }

    @Test fun reselectingAnOlderFrameAtTheSameOffsetCannotDriveTheClockOrStop() {
        val old = take.Frame(state.copy(speaking = ContactId("old")), emptyList(),
            Hand.AWAITING_RECORDER_STOP, 0, 8_000, 800)
        selected = old
        assertEquals(0L, take.timeMs(old, 0))
        val current = take.Frame(state.copy(speaking = ContactId("new")), emptyList(), Hand.INERT, 0, 2_000, 800)
        selected = current
        assertEquals(1_000L, take.timeMs(current, 400))
        selected = old
        assertNull(take.timeMs(old, 800))
        assertEquals(IGNORED, stop.press(old))
        selected = current
        assertEquals(2_000L, take.timeMs(current, 800))
        assertEquals(0, acts)
    }

    @Test fun speakingRetiresTheQueuedGestureBeforeCallingThePublisher() {
        val old = show(Hand.AWAITING_RECORDER_STOP)
        val guest = ContactId("guest")
        val line = RecordingRow(2_000, guest, "Green", false)
        val next = assertNotNull(take.speaking(old, guest, line, 0, 800) {
            assertEquals(IGNORED, stop.press(old))
            assertNull(take.timeMs(old, 400))
            assertNull(take.speaking(old, guest, line, 0, 800) { fail("recursive publication") })
            it.copy(speaking = guest)
        })
        selected = next
        assertEquals(1_000L, take.timeMs(next, 400))
        assertEquals(ACT, stop.press(next))
        assertEquals(1, acts)
    }

    @Test fun missingSpeakerReplyCannotReviveTheQueuedStop() = loseReply(false)

    @Test fun throwingSpeakerPublisherCannotReviveTheQueuedStop() = loseReply(true)

    private fun loseReply(throwing: Boolean) {
        val old = show(Hand.AWAITING_RECORDER_STOP)
        val other = LiveRecording(thread, { selected }) { fail("foreign stop") }
        val fresh = other.Frame(state.copy(), old.rows, old.hand, 0)
        val guest = ContactId("guest")
        val line = RecordingRow(2_000, guest, "Green", false)
        fun publish() = take.speaking(old, guest, line, 0, 800) {
            selected = fresh
            if (throwing) error("lost reply")
            null
        }
        if (throwing) assertFailsWith<IllegalStateException> { publish() } else assertNull(publish())
        assertSame(fresh, other.frame())
        selected = old
        assertEquals(IGNORED, stop.press(old))
        assertNull(take.timeMs(old, 400))
        assertNull(take.speaking(old, guest, line, 0, 800) { fail("stale publication") })
        assertEquals(0, acts)
    }

    @Test fun anUnboundReadInsidePublicationCannotDiscardTheNewFrame() = handoff(null)

    @Test fun aForeignReadInsidePublicationCannotDiscardTheNewFrame() {
        val other = LiveRecording(thread, { selected }) { fail("foreign stop") }
        handoff(other.Frame(state.copy(), emptyList(), Hand.NUDGED_RECORDER_STOP, 0))
    }

    private fun handoff(transient: LiveRecording.Frame?) {
        val guest = ContactId("guest")
        val line = RecordingRow(2_000, guest, "Green", false)
        val old = take.Frame(state, emptyList(), Hand.NUDGED_RECORDER_STOP, 0, line.offsetMs, 800)
        selected = old
        assertEquals(1_000L, take.timeMs(old, 400))
        lateinit var fresh: LiveRecording.Frame
        assertNull(take.speaking(old, guest, line, 0, 800) {
            fresh = take.Frame(it.copy(speaking = guest), old.rows, old.hand, 0, line.offsetMs, 800, line)
            selected = transient
            assertEquals(IGNORED, stop.press(old))
            assertNull(take.timeMs(old, 800))
            selected = fresh
            assertFalse(stop.takePulse(fresh))
            assertNull(take.timeMs(fresh, 800))
            null
        })
        selected = old
        assertNull(take.timeMs(old, 800))
        assertFalse(stop.takePulse(old))
        assertEquals(IGNORED, stop.press(old))
        selected = fresh
        assertSame(fresh, take.frame())
        assertEquals(1_000L, take.timeMs(fresh, 200))
        assertEquals(1_500L, take.timeMs(fresh, 600))
        assertTrue(stop.takePulse(fresh))
        assertFalse(stop.takePulse(fresh))
        assertEquals(ACT, stop.press(fresh))
        assertEquals(IGNORED, stop.press(fresh))
        assertEquals(1, acts)
    }

    private enum class Reply { SUCCESS, MISSING, THROWING }

    @Test fun aSuccessfulReplyWithNoFocusRetiresTheIssuedStop() = lostFocus(Reply.SUCCESS, foreign = false)
    @Test fun aSuccessfulReplyWithForeignFocusRetiresTheIssuedStop() = lostFocus(Reply.SUCCESS, foreign = true)
    @Test fun aMissingReplyWithNoFocusRetiresTheIssuedStop() = lostFocus(Reply.MISSING, foreign = false)
    @Test fun aMissingReplyWithForeignFocusRetiresTheIssuedStop() = lostFocus(Reply.MISSING, foreign = true)
    @Test fun aThrowingReplyWithNoFocusRetiresTheIssuedStop() = lostFocus(Reply.THROWING, foreign = false)
    @Test fun aThrowingReplyWithForeignFocusRetiresTheIssuedStop() = lostFocus(Reply.THROWING, foreign = true)

    private fun lostFocus(reply: Reply, foreign: Boolean) {
        val guest = ContactId("guest")
        val line = RecordingRow(2_000, guest, "Green", false)
        val other = LiveRecording(thread, { selected }) { fail("foreign stop") }
        val away = if (foreign) other.Frame(state.copy(speaking = guest), emptyList(),
            Hand.NUDGED_RECORDER_STOP, 0, line.offsetMs, 800, line) else null
        val loss = IllegalStateException("speaker reply lost")
        val old = take.Frame(state, emptyList(), Hand.NUDGED_RECORDER_STOP, 0, line.offsetMs, 800)
        selected = old
        assertEquals(1_000L, take.timeMs(old, 400))
        lateinit var issued: LiveRecording.Frame
        fun publish() = take.speaking(old, guest, line, 0, 800) {
            val committed = it.copy(speaking = guest)
            issued = take.Frame(committed, old.rows, old.hand, 0, line.offsetMs, 800, line)
            selected = issued
            assertEquals(IGNORED, stop.press(issued))
            selected = away
            when (reply) {
                Reply.SUCCESS -> committed
                Reply.MISSING -> null
                Reply.THROWING -> throw loss
            }
        }
        if (reply == Reply.THROWING) assertSame(loss, assertFailsWith<IllegalStateException> { publish() })
        else assertNull(publish())
        // Reselect the issued preview and press before any intervening draw or gesture.
        for (stale in listOf(issued, old)) {
            selected = stale
            assertEquals(IGNORED, stop.press(stale))
            assertFalse(stop.takePulse(stale))
            assertNull(take.timeMs(stale, 800))
        }
        if (away != null) {
            selected = away
            assertEquals(issued.state, away.state)
            assertSame(away, other.frame())
        }
        val approved = take.Frame(issued.state, issued.rows, issued.hand, 0, line.offsetMs, 800, line)
        selected = approved
        assertEquals(1_000L, take.timeMs(approved, 200))
        assertEquals(1_500L, take.timeMs(approved, 600))
        assertTrue(stop.takePulse(approved))
        assertEquals(ACT, stop.press(approved))
        assertEquals(IGNORED, stop.press(approved))
        assertEquals(1, acts)
    }

    @Test fun unreadableFocusCannotMaskTheOriginalFailureOrReviveTheIssuedStop() {
        val guest = ContactId("guest")
        val line = RecordingRow(2_000, guest, "Green", false)
        val loss = IllegalStateException("speaker reply lost")
        val unreadable = IllegalArgumentException("no selection")
        var reading = true
        val live = LiveRecording(thread, { if (reading) selected else throw unreadable }) { acts++ }
        val old = live.Frame(state, emptyList(), Hand.NUDGED_RECORDER_STOP, 0)
        selected = old
        lateinit var issued: LiveRecording.Frame
        assertSame(loss, assertFailsWith<IllegalStateException> {
            live.speaking(old, guest, line, 0, 800) {
                issued = live.Frame(it.copy(speaking = guest), old.rows, old.hand, 0, line.offsetMs, 800, line)
                reading = false
                throw loss
            }
        })
        reading = true
        selected = issued
        assertEquals(IGNORED, live.stop.press(issued))
        assertFalse(live.stop.takePulse(issued))
        assertSame(unreadable, loss.suppressed.single())
        assertEquals(0, acts)
    }

    @Test fun unreadableFocusDuringDrawRetiresTheFrameBeforeAQueuedPress() {
        val lost = IllegalStateException("selection unavailable")
        var readable = true
        val live = LiveRecording(thread, { if (readable) selected else throw lost }) { acts++ }
        val ready = live.Frame(state, emptyList(), Hand.NUDGED_RECORDER_STOP, 0)
        selected = ready
        val queued = { live.stop.press(ready) }
        readable = false
        assertSame(lost, assertFailsWith<IllegalStateException> { live.timeMs(ready, 0) })
        readable = true
        assertEquals(IGNORED, queued())
        assertFalse(live.stop.takePulse(ready))
        assertNull(live.frame())
        val fresh = live.Frame(state, emptyList(), ready.hand, 0)
        selected = fresh
        assertTrue(live.stop.takePulse(fresh))
        assertEquals(ACT, live.stop.press(fresh))
        assertEquals(1, acts)
    }

    @Test fun ambiguousDeliveryAndRecursivePressCannotReleaseTwice() {
        val live = LiveRecording(thread, { selected }) { frame ->
            acts++
            assertEquals(IGNORED, frame.take.stop.press(frame))
            error("lost acknowledgement")
        }
        val first = live.Frame(state, emptyList(), Hand.AWAITING_RECORDER_STOP, 0)
        selected = first
        assertFailsWith<IllegalStateException> { live.stop.press(first) }
        val restored = live.Frame(state, emptyList(), first.hand, 0)
        selected = restored
        assertEquals(IGNORED, live.stop.press(restored))
        assertEquals(1, acts)
    }

    @Test fun twentyCompressedRowsNeverRegressOrRunPastTheEndpoint() {
        val rows = mutableListOf<RecordingRow>()
        repeat(20) { i ->
            val start = i * 1_000L
            val at = i * 250L
            if (i > 0) rows.add(RecordingRow(start, null, "row", true))
            val f = take.Frame(state.copy(elapsedMs = start), rows.toList(), Hand.INERT, at, start + 1000, 250)
            selected = f
            assertEquals(start, take.timeMs(f, at))
            assertEquals(start + 500, take.timeMs(f, at + 125))
            assertEquals(start + 500, take.timeMs(f, at + 60))
            assertEquals(start + 1000, take.timeMs(f, at + 2500))
        }
        assertNull(take.timeMs(show(Hand.INERT), 0))
    }

    @Test fun instantAndUncertainFramesDoNotOverflowOrAct() {
        val f = take.Frame(state, emptyList(), Hand.INERT, 0, Long.MAX_VALUE)
        selected = f
        assertEquals(Long.MAX_VALUE, take.timeMs(f, 0))
        val invalid = take.Frame(state.copy(elapsedMs = 1), emptyList(), Hand.AWAITING_RECORDER_STOP, 0)
        selected = invalid
        assertNull(take.frame())
        assertEquals(IGNORED, stop.press(invalid))
    }
}
