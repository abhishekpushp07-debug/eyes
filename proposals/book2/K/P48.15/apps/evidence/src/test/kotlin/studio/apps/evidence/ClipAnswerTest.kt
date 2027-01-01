package studio.apps.evidence

import studio.apps.evidence.clip.ClipAnswer
import studio.apps.evidence.clip.ClipForm
import studio.apps.evidence.clip.ClipQuestion
import studio.apps.evidence.clip.ClipViewer
import studio.apps.evidence.clip.Handle
import studio.apps.evidence.clip.Ring
import studio.apps.evidence.clip.StepControls
import studio.apps.evidence.clip.StretchHandles
import studio.kernel.AssetId
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.RegionId
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ClipAnswerTest {
    private val id = AssetId("sample")
    private val clip = ClipRef(id, true, false, 100, 25)
    private val fake = FakeVideoEngine { 0L }
    private lateinit var steps: StepControls
    private val viewer = ClipViewer(object : VideoEngine {
        override fun open(clip: ClipRef): ClipPlayback = fake.open(clip).also { steps = StepControls(it) }
    }, clip)
    private var cancels = 0
    private val sent = mutableListOf<Target>()

    private fun answer(form: ClipForm) = ClipAnswer(clip, form) { cancels++ }

    private fun ClipAnswer.at(frame: Int) {
        viewer.drawFrame(0)
        steps.seek(frame)
        present(viewer.drawFrame(), viewer.playbackState.value)
    }

    @Test fun momentTracksPresentedStepsEvenAfterDecoderLoss() {
        val a = answer(ClipForm.MOMENT)
        a.at(12)
        fake.loseDecoder()
        steps.hold(true)
        steps.tick()
        steps.release()
        a.present(viewer.drawFrame(), viewer.playbackState.value)
        assertEquals(25, fake.stillFrame())
        val shown = assertNotNull(a.preview)
        assertTrue(a.confirmed(shown, sent::add))
        assertEquals(Moment(id, 13), sent.single())
    }

    @Test fun postersPlayAndUnpresentedSeeksOfferNothing() {
        val a = answer(ClipForm.MOMENT)
        a.present(viewer.drawFrame(), PlaybackState.Ready)
        assertNull(a.preview)
        a.present(viewer.drawFrame(0), PlaybackState.Ready)
        assertEquals(Moment(id, 0), a.preview?.target)
        viewer.togglePlay()
        a.present(viewer.drawFrame(), viewer.playbackState.value)
        assertNull(a.preview)
        steps.seek(10)
        a.present(9, viewer.playbackState.value)
        assertNull(a.preview)
        a.present(100, PlaybackState.Paused(100))
        assertNull(a.preview)
        a.present(99, PlaybackState.Ended)
        assertEquals(Moment(id, 99), a.preview?.target)
        a.present(99, PlaybackState.Failed("test"))
        assertNull(a.preview)
    }

    @Test fun halfSetStretchSurvivesDepartureButUnfinishedDragDoesNot() {
        val a = answer(ClipForm.STRETCH)
        a.at(14)
        a.mark(Handle.FROM)
        a.drag(Handle.TO, 71f, 100f)
        assertEquals(71, a.handles.to)
        a.leave()
        a.lift()
        a.at(84)
        assertEquals(StretchHandles(14, null), a.handles)
        assertNull(a.preview)
        a.mark(Handle.TO)
        assertTrue(a.confirmed(assertNotNull(a.preview), sent::add))
        assertEquals(Stretch(id, 14, 84), sent.single())
    }

    @Test fun handleDragUsesStripCellsAndPreviewsOnlyOrderedSelections() {
        val a = answer(ClipForm.STRETCH)
        a.at(50)
        a.mark(Handle.TO)
        a.drag(Handle.FROM, 170f, 200f)
        a.lift()
        assertNull(a.preview)
        a.playSelection { error("crossed") }
        a.drag(Handle.FROM, 59f, 200f)
        a.lift()
        a.drag(Handle.TO, 200f, 200f)
        assertNull(a.preview)
        a.lift()
        assertEquals(Stretch(id, 29, 99), a.preview?.target)
        val played = mutableListOf<IntRange>()
        a.playSelection {
            assertNull(a.preview)
            played += it
        }
        assertEquals(29..99, played.single())
        assertNull(a.preview)
        a.at(99)
        assertEquals(Stretch(id, 29, 99), a.preview?.target)
    }

    private fun stretch(cancel: () -> Unit) = ClipAnswer(clip, ClipForm.STRETCH, cancel).apply {
        at(8)
        mark(Handle.FROM)
        at(13)
        mark(Handle.TO)
    }

    @Test fun redrawDuringDragCancellationSeesTheNewCellBeforeLift() {
        var onCancel: () -> Unit = {}
        fake.loseDecoder()
        val a = stretch { onCancel() }
        val old = assertNotNull(a.preview)
        var drawn: StretchHandles? = null
        onCancel = {
            a.present(viewer.drawFrame(), viewer.playbackState.value)
            drawn = a.handles
            assertNull(a.preview)
            assertEquals(StretchHandles(8, 13), a.committed)
        }
        a.drag(Handle.FROM, 4f, 100f)
        assertEquals(25, fake.stillFrame())
        assertEquals(StretchHandles(4, 13), drawn)
        assertFalse(a.confirmed(old, sent::add))
        onCancel = {}
        a.lift()
        assertEquals(Stretch(id, 4, 13), a.preview?.target)
        assertTrue(sent.isEmpty())
    }

    @Test fun laterDragOfTheSameHandleWinsEvenAfterInterruption() {
        for (interrupt in listOf(false, true)) {
            var onCancel: () -> Unit = {}
            val a = stretch { onCancel() }
            onCancel = {
                onCancel = {}
                if (interrupt) a.cancel()
                a.drag(Handle.TO, 71f, 100f)
            }
            a.drag(Handle.TO, 42f, 100f)
            assertNull(a.preview)
            a.lift()
            assertEquals(Stretch(id, 8, 71), a.preview?.target)
        }
    }

    @Test fun cancellationCannotRestoreAPreviewOverANewDrag() {
        var onCancel: () -> Unit = {}
        val a = stretch { onCancel() }
        a.drag(Handle.TO, 42f, 100f)
        onCancel = {
            onCancel = {}
            a.drag(Handle.TO, 71f, 100f)
        }
        a.cancel()
        assertEquals(StretchHandles(8, 71), a.handles)
        assertNull(a.preview)
        a.playSelection { error("Unfinished drag played $it") }
        a.lift()
        assertTrue(a.confirmed(assertNotNull(a.preview), sent::add))
        assertEquals(Stretch(id, 8, 71), sent.single())
    }

    @Test fun presentingTheSamePausedFrameDuringCancellationSupersedesPlay() {
        var onCancel: () -> Unit = {}
        fake.loseDecoder()
        val a = stretch { onCancel() }
        val old = assertNotNull(a.preview)
        var fresh = old
        onCancel = {
            onCancel = {}
            assertNull(a.preview)
            a.present(viewer.drawFrame(), viewer.playbackState.value)
            fresh = assertNotNull(a.preview)
        }
        val played = mutableListOf<IntRange>()
        a.playSelection { played += it }
        assertEquals(25, fake.stillFrame())
        assertFalse(a.confirmed(old, sent::add))
        assertSame(fresh, a.preview)
        assertTrue(a.confirmed(fresh, sent::add))
        assertEquals(Stretch(id, 8, 13), sent.single())
        assertTrue(played.isEmpty(), "Stale playback $played")
    }

    @Test fun withdrawalDuringCancellationStopsPlayWithoutCancellingTwice() {
        var onCancel: () -> Unit = {}
        val a = stretch { onCancel() }
        val old = assertNotNull(a.preview)
        onCancel = {
            cancels++
            a.leave()
        }
        val played = mutableListOf<IntRange>()
        a.playSelection { played += it }
        assertEquals(1, cancels)
        assertNull(a.preview)
        assertFalse(a.confirmed(old, sent::add))
        assertTrue(played.isEmpty(), "Playback after withdrawal $played")

        onCancel = {}
        a.at(13)
        assertEquals(Stretch(id, 8, 13), a.preview?.target)
        a.playSelection { played += it }
        assertEquals(8..13, played.single())
    }

    @Test fun leavingAgainAfterPresentationCannotRevivePlay() {
        var onCancel: () -> Unit = {}
        val a = stretch { onCancel() }
        onCancel = {
            onCancel = {}
            a.present(viewer.drawFrame(), viewer.playbackState.value)
            assertNotNull(a.preview)
            a.leave()
        }
        a.playSelection { error("Stale playback $it") }
        assertNull(a.preview)
        assertTrue(sent.isEmpty())
    }

    @Test fun cancellationOrInvalidPointerDropsTheUncommittedDrag() {
        val a = answer(ClipForm.STRETCH)
        a.at(0)
        a.mark(Handle.FROM)
        a.mark(Handle.TO)
        val before = assertNotNull(a.preview)
        assertEquals(Stretch(id, 0, 0), before.target)
        a.drag(Handle.TO, 7f, 10f)
        a.cancel()
        a.lift()
        a.drag(Handle.TO, 6f, 10f)
        a.drag(Handle.TO, Float.NaN, 10f)
        a.lift()
        assertEquals(before.target, a.preview?.target)
        assertFalse(a.confirmed(before, sent::add))
    }

    @Test fun secondTouchMovesRingAndAMissClearsItWithoutSending() {
        val a = answer(ClipForm.REGION)
        a.at(35)
        a.touch(.1f, .4f) { _, _, _ -> RegionId("a") }
        val first = assertNotNull(a.preview)
        a.touch(.8f, .6f) { frame, x, y ->
            assertEquals(35, frame)
            assertEquals(.8f, x)
            assertEquals(.6f, y)
            RegionId("b")
        }
        assertEquals(Ring(.8f, .6f, RegionId("b")), a.ring)
        assertFalse(a.confirmed(first, sent::add))
        a.touch(.9f, .1f) { _, _, _ -> null }
        assertNull(a.ring)
        assertNull(a.preview)
        a.touch(Float.NaN, .1f) { _, _, _ -> error("outside") }
        assertTrue(sent.isEmpty())
    }

    @Test fun regionHitCannotSurviveWithdrawalAndReturnToTheSameFrame() {
        val a = answer(ClipForm.REGION)
        a.at(35)
        a.touch(.2f, .3f) { _, _, _ -> RegionId("old") }
        val old = assertNotNull(a.preview)
        a.touch(.4f, .5f) { frame, _, _ ->
            a.leave()
            assertNull(a.ring)
            assertFalse(a.confirmed(old, sent::add))
            a.touch(.6f, .7f) { _, _, _ -> error("withdrawn") }
            fake.loseDecoder()
            a.at(frame)
            assertEquals(25, fake.stillFrame())
            RegionId("late")
        }
        assertNull(a.ring)
        assertNull(a.preview)
        a.touch(.8f, .9f) { frame, _, _ ->
            a.present(frame, PlaybackState.Paused(frame))
            RegionId("live")
        }
        assertTrue(a.confirmed(assertNotNull(a.preview), sent::add))
        assertEquals(RegionAt(id, 35, RegionId("live")), sent.single())
    }

    @Test fun interruptedHitCannotReplaceANewerSelectionOrClearItsConfirmation() {
        val a = answer(ClipForm.REGION)
        a.at(35)
        a.touch(.2f, .3f) { _, _, _ ->
            a.cancel()
            RegionId("cancelled")
        }
        assertNull(a.preview)
        val before = cancels
        a.touch(.4f, .5f) { _, _, _ ->
            a.touch(.6f, .7f) { _, _, _ -> RegionId("newer") }
            null
        }
        assertEquals(before + 1, cancels)
        assertEquals(Ring(.6f, .7f, RegionId("newer")), a.ring)
        assertEquals(RegionAt(id, 35, RegionId("newer")), a.preview?.target)
        assertTrue(sent.isEmpty())
    }

    @Test fun allFormsWaitForTheBarAndRejectAnOldConfirmationAfterReturn() {
        for (form in ClipForm.entries) {
            val a = answer(form)
            a.at(20)
            a.mark(Handle.FROM)
            a.at(60)
            a.mark(Handle.TO)
            a.touch(.5f, .5f) { _, _, _ -> RegionId("x") }
            val shown = assertNotNull(a.preview)
            val count = cancels
            a.present(60, PlaybackState.Paused(60))
            assertSame(shown, a.preview)
            assertEquals(count, cancels)
            assertTrue(sent.isEmpty())
            a.leave()
            assertTrue(cancels > count)
            a.at(60)
            a.touch(.5f, .5f) { _, _, _ -> RegionId("x") }
            assertFalse(a.confirmed(shown, sent::add))
            assertTrue(a.confirmed(assertNotNull(a.preview), sent::add))
            val expected = when (form) {
                ClipForm.MOMENT -> Moment(id, 60)
                ClipForm.STRETCH -> Stretch(id, 20, 60)
                ClipForm.REGION -> RegionAt(id, 60, RegionId("x"))
            }
            assertEquals(expected, sent.single())
            sent.clear()
        }
    }

    @Test fun replacementDuringPresentationRetiresTheVisitBeforeCancellationReturns() {
        val question = ClipQuestion(clip, ClipForm.MOMENT)
        lateinit var old: ClipAnswer
        lateinit var live: ClipAnswer
        val retiredAtCancel = mutableListOf<Boolean>()
        old = question.enter {
            retiredAtCancel += old.retired
            if (retiredAtCancel.size == 1) {
                live = question.enter {}
                live.present(viewer.drawFrame(), viewer.playbackState.value)
            }
        }
        fake.loseDecoder()
        old.at(13)
        assertEquals(listOf(false, true), retiredAtCancel)
        assertTrue(old.retired)
        assertFalse(live.retired)
        assertNull(old.preview)
        assertEquals(25, fake.stillFrame())
        val shown = assertNotNull(live.preview)
        assertFalse(old.confirmed(shown, sent::add))
        assertTrue(live.confirmed(shown, sent::add))
        assertEquals(Moment(id, 13), sent.single())
    }

    @Test fun presentingInsideDepartureKeepsTheNewPreviewOnTheSameStill() {
        var onCancel: () -> Unit = {}
        val a = ClipAnswer(clip, ClipForm.MOMENT) { onCancel() }
        fake.loseDecoder()
        a.at(13)
        val previous = assertNotNull(a.preview)
        var fresh = a.preview
        onCancel = {
            onCancel = {}
            a.present(13, PlaybackState.Paused(13))
            fresh = assertNotNull(a.preview)
        }
        a.leave()
        assertEquals(25, fake.stillFrame())
        assertFalse(a.confirmed(previous, sent::add))
        assertTrue(a.confirmed(assertNotNull(fresh), sent::add))
        assertEquals(Moment(id, 13), sent.single())
    }

    @Test fun retiredFrameAndGestureCallbacksCannotChangeTheNextVisit() {
        val question = ClipQuestion(clip, ClipForm.STRETCH)
        val old = question.enter { cancels++ }
        old.at(14)
        old.mark(Handle.FROM)
        old.drag(Handle.TO, 55f, 100f)
        val live = question.enter { cancels++ }
        live.at(72)
        assertEquals(StretchHandles(14, null), live.handles)
        live.mark(Handle.TO)
        val shown = assertNotNull(live.preview)
        val before = cancels
        old.present(12, PlaybackState.Paused(12))
        old.mark(Handle.FROM)
        old.lift()
        old.cancel()
        old.retire()
        assertEquals(before, cancels)
        assertNull(old.preview)
        assertFalse(old.confirmed(shown, sent::add))
        assertSame(shown, live.preview)
        assertTrue(live.confirmed(shown, sent::add))
        assertEquals(Stretch(id, 14, 72), sent.single())
    }

    @Test fun disconnectBeforeReturnAndDuringHitTestingIsTerminal() {
        val question = ClipQuestion(clip, ClipForm.REGION)
        val old = question.enter { cancels++ }
        old.at(35)
        old.touch(.5f, .5f) { _, _, _ ->
            old.retire()
            RegionId("late")
        }
        old.present(35, PlaybackState.Paused(35))
        old.touch(.5f, .5f) { _, _, _ -> error("retired") }
        assertNull(old.ring)
        assertNull(old.preview)
        val live = question.enter { cancels++ }
        live.at(35)
        live.touch(.5f, .5f) { _, _, _ -> RegionId("current") }
        assertEquals(RegionAt(id, 35, RegionId("current")), live.preview?.target)
    }
}
