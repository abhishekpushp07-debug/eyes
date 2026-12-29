package studio.apps.recorder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import studio.apps.recorder.play.RecordingView
import studio.apps.recorder.play.RecordingView.Action
import studio.apps.recorder.play.RecordingView.Request
import studio.apps.recorder.play.openRecording
import studio.engine.syntheticHit
import studio.kernel.ThreadId

class SearchPlaybackTest {
    @Test fun sameTickHighlightsLastButOffersTheExactHitForEvidenceAndAnswers() {
        val hit = syntheticHit()
        val requests = mutableListOf<Request>()
        val question = RecordingView.Question("q")
        val view = hit.openRecording({ question }, requests::add)
        assertEquals(2, hit.selectedRow)
        assertEquals("Amber", view.rows[hit.selectedRow].text)
        assertEquals("Green", view.highlighted?.text)
        assertEquals(250L, view.scrubber.positionMs)
        assertFalse(view.scrubber.playing)
        assertEquals(listOf(100L, 250L, 250L), view.scrubber.ticksMs)
        assertNull(view.longPress(1))
        assertNotNull(view.longPress(hit.selectedRow)).choose(Action.SAVE)
        assertNotNull(view.longPress(hit.selectedRow)).choose(Action.ANSWER)
        val target = RecordingView.MessageTarget(ThreadId("studio"), "selected")
        assertEquals(listOf<Request>(Request.Save(target), Request.Answer("q", target)), requests)
    }

    @Test fun replayStartsFromZeroAndDisposalInvalidatesPendingActions() {
        val view = syntheticHit().openRecording({ null }) { error("retired action") }
        assertEquals("no audio kept", view.audioNote)
        view.scrubber.play()
        view.scrubber.advanceBy(350)
        assertEquals(600L, view.scrubber.positionMs)
        assertFalse(view.scrubber.playing)
        view.scrubber.play()
        assertEquals(0L, view.scrubber.positionMs)
        assertNull(view.highlighted)
        view.scrubber.advanceBy(150)
        assertEquals("Blue", view.highlighted?.text)
        val old = assertNotNull(view.longPress(2))
        view.close()
        old.choose(Action.SAVE)
    }
}
