package studio.apps.evidence

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.evidence.clip.ClipButton
import studio.apps.evidence.clip.ClipForm
import studio.apps.evidence.clip.FilmStrip
import studio.apps.evidence.clip.Handle
import studio.script.model.ir.Moment
import studio.script.model.ir.Stretch
import studio.ui.phone.media.ImagePoint

class ClipTwinsTest {
    @Test fun aPartialStretchSurvivesTwoReplacementsButRejectedDeliveryDoesNot() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.STRETCH, small)) {
            tap("DESCRIPTION", "First change", "FROM")
            answer.drag(Handle.TO, 54f, 100f)
            assertEquals(54, answer.handles.to)
            val middle = ClipRoute(ClipForm.STRETCH, small, previous = question)
            answer.lift()
            middle.tap("DESCRIPTION", "Second change")
            assertEquals(13, middle.answer.handles.from)
            assertNull(middle.answer.handles.to)
            assertNull(middle.answer.preview)
            middle.tap("TO", "ARM")
            val expected = Stretch(clip.assetId, 13, 68)
            assertEquals(expected, middle.answer.preview?.target)
            val failure = IllegalStateException("replaced during dispatch")
            lateinit var rejected: () -> Unit
            lateinit var stale: () -> List<ClipButton>?
            lateinit var live: ClipRoute
            lateinit var draw: () -> List<ClipButton>?
            middle.dispatch = {
                rejected = it
                stale = middle.queue()
                live = ClipRoute(ClipForm.STRETCH, small, previous = question)
                live.tap("DESCRIPTION", "Second change", "ARM")
                draw = live.queue()
                throw failure
            }
            assertTrue(failure === assertFailsWith<IllegalStateException> { middle.tap("CONFIRM") })
            assertNull(stale())
            val confirm = findButton(checkNotNull(draw()), "CONFIRM")
            rejected()
            middle.described.close()
            described.close()
            rejected()
            assertNull(stale())
            assertEquals(0, middle.confirmations)
            assertTrue(middle.sent.isEmpty())
            assertEquals(expected, live.answer.preview?.target)
            confirm.activate()
            confirm.activate()
            assertEquals(1, live.confirmations)
            assertEquals(expected, live.sent.single())
        }
    }

    @Test fun dismissingTheOldCoverDuringNavigationCannotWithdrawTheNewAttempt() {
        with(ClipRoute(ClipForm.MOMENT, small = false)) {
            tap("DESCRIPTION", "First change", "ARM")
            lateinit var dismiss: () -> Unit
            lateinit var fresh: ClipRoute
            lateinit var next: () -> Unit
            lateinit var draw: () -> List<ClipButton>?
            val failure = IllegalStateException("navigation rejected dispatch")
            dispatch = { rejected ->
                afterCancel = {
                    afterCancel = {}
                    dismiss = described.block()
                    val covered = queue()
                    fresh = ClipRoute(ClipForm.MOMENT, small = false, previous = question)
                    fresh.tap("DESCRIPTION", "First change")
                    next = fresh.delayedConfirmation()
                    draw = fresh.queue()
                    dismiss()
                    rejected()
                    assertNull(covered())
                }
                tap("NEXT")
                throw failure
            }
            assertTrue(failure === assertFailsWith<IllegalStateException> { tap("CONFIRM") })
            assertEquals(13, player.frame())
            assertEquals(0, confirmations)
            dismiss()
            findButton(checkNotNull(draw()), "ARM")
            described.close()
            dismiss()
            next()
            next()
            assertEquals(1, fresh.confirmations)
            assertEquals(Moment(clip.assetId, 13), fresh.sent.single())
            assertEquals(25, fresh.engine.stillFrame())
        }
    }

    @Test fun rejectedDispatchCannotPublishAnOldDrawOverTheReplacementVisit() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.MOMENT, small)) {
            tap("DESCRIPTION", "First change", "ARM")
            lateinit var old: () -> Unit
            lateinit var stale: () -> List<ClipButton>?
            lateinit var fresh: ClipRoute
            lateinit var draw: () -> List<ClipButton>?
            val failure = IllegalStateException("replaced before dispatch returned")
            dispatch = {
                old = it
                stale = queue()
                fresh = ClipRoute(ClipForm.MOMENT, small, previous = question)
                fresh.tap("DESCRIPTION", "First change", "ARM")
                draw = fresh.queue()
                throw failure
            }
            assertTrue(failure === assertFailsWith<IllegalStateException> { tap("CONFIRM") })
            old()
            assertNull(stale())
            val confirm = findButton(checkNotNull(draw()), "CONFIRM")
            described.close()
            old()
            assertNull(stale())
            assertNull(draw())
            assertEquals(0, confirmations)
            assertTrue(sent.isEmpty())
            confirm.activate()
            confirm.activate()
            assertEquals(1, fresh.confirmations)
            assertEquals(Moment(clip.assetId, 13), fresh.sent.single())
            assertEquals(if (small) null else 25, fresh.engine.stillFrame())
        }
    }

    @Test fun navigationInsideDispatchCancelsOnlyTheOutgoingPress() {
        for (small in listOf(false, true)) for (action in listOf("DESCRIPTION", "ZOOM_IN", "NEXT", "Second change")) {
            with(ClipRoute(ClipForm.MOMENT, small)) {
                tap("DESCRIPTION", "First change", "ARM")
                val shown = checkNotNull(answer.preview)
                lateinit var retry: () -> Unit
                dispatch = { old ->
                    tap(action)
                    if (action == "NEXT" || action == "Second change") {
                        assertEquals(if (action == "NEXT") 14 else 68, player.frame())
                        tap("First change")
                    } else {
                        assertTrue(answer.preview === shown)
                    }
                    old()
                    retry = delayedConfirmation()
                    old()
                }
                tap("CONFIRM")
                assertEquals(0, confirmations)
                assertTrue(sent.isEmpty())
                retry()
                retry()
                assertEquals(1, confirmations)
                assertEquals(Moment(clip.assetId, 13), sent.single())
                assertEquals(if (small) null else 25, engine.stillFrame())
            }
        }
    }

    @Test fun cancellationInsideDispatchRetiresDeliveryBeforeTheCoverReturns() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.MOMENT, small)) {
            tap("DESCRIPTION", "First change", "ARM")
            lateinit var retry: () -> Unit
            dispatch = { old ->
                afterCancel = { old() }
                val dismiss = described.block()
                afterCancel = {}
                assertTrue(buttons().isEmpty())
                dismiss()
                retry = delayedConfirmation()
                old()
            }
            tap("CONFIRM")
            assertEquals(0, confirmations)
            assertTrue(sent.isEmpty())
            retry()
            assertEquals(Moment(clip.assetId, 13), sent.single())
            assertEquals(if (small) null else 25, engine.stillFrame())
        }
    }

    @Test fun rejectedDispatchRevokesItsCallbackAndPreservesANestedRetry() {
        for (nested in listOf(false, true)) with(ClipRoute(ClipForm.MOMENT, small = false)) {
            tap("DESCRIPTION", "First change", "ARM")
            val shown = checkNotNull(answer.preview)
            lateinit var rejected: () -> Unit
            lateinit var retry: () -> Unit
            val failure = IllegalStateException("dispatch rejected")
            dispatch = {
                rejected = it
                if (nested) {
                    tap("ZOOM_IN")
                    retry = delayedConfirmation()
                }
                throw failure
            }
            assertTrue(failure === assertFailsWith<IllegalStateException> { tap("CONFIRM") })
            rejected()
            assertEquals(0, confirmations)
            assertTrue(sent.isEmpty())
            assertTrue(answer.preview === shown)
            if (!nested) retry = delayedConfirmation()
            rejected()
            retry()
            retry()
            assertEquals(1, confirmations)
            assertEquals(Moment(clip.assetId, 13), sent.single())
            assertEquals(25, engine.stillFrame())
        }
    }

    @Test fun sendingCanReenterDeliveryAndNavigateWithoutRepeatingTheAnswer() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.MOMENT, small)) {
            tap("DESCRIPTION", "First change", "ARM")
            lateinit var first: () -> Unit
            lateinit var next: () -> Unit
            val failure = IllegalStateException("dispatch failed after delivery")
            dispatch = {
                first = it
                first()
                throw failure
            }
            afterSend = {
                afterSend = {}
                first()
                tap("NEXT")
                next = delayedConfirmation()
                first()
            }
            assertTrue(failure === assertFailsWith<IllegalStateException> { tap("CONFIRM") })
            first()
            assertEquals(1, confirmations)
            assertEquals(Moment(clip.assetId, 13), sent.single())
            assertEquals(14, player.frame())
            next()
            next()
            assertEquals(2, confirmations)
            assertEquals(Moment(clip.assetId, 14), sent.last())
            assertEquals(if (small) null else 25, engine.stillFrame())
        }
    }

    @Test fun aDelayedConfirmationCannotFollowADismissalBackToTheSameFrame() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.MOMENT, small)) {
            tap("DESCRIPTION", "First change")
            val old = delayedConfirmation()
            val staleDraw = queue()
            val dismiss = described.block()
            dismiss()
            val next = described.block()
            dismiss()
            assertTrue(buttons().isEmpty())
            next()
            val current = delayedConfirmation()
            assertEquals(null, staleDraw())
            dismiss()
            old()
            assertEquals(0, confirmations)
            assertTrue(sent.isEmpty())
            current()
            current()
            assertEquals(1, confirmations)
            assertEquals(Moment(clip.assetId, 13), sent.single())
            assertEquals(if (small) null else 25, engine.stillFrame())
        }
    }

    @Test fun aNewVisitRetiresDeliveryEvenBeforeTheOldSurfaceCloses() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.MOMENT, small)) {
            tap("DESCRIPTION", "First change")
            val old = delayedConfirmation()
            val fresh = ClipRoute(ClipForm.MOMENT, small, previous = question)
            fresh.tap("DESCRIPTION", "First change")
            val current = fresh.delayedConfirmation()
            old()
            described.close()
            old()
            assertEquals(0, confirmations)
            assertTrue(sent.isEmpty())
            assertTrue(fresh.sent.isEmpty())
            current()
            assertEquals(Moment(clip.assetId, 13), fresh.sent.single())
            assertEquals(if (small) null else 25, fresh.engine.stillFrame())
        }
    }

    @Test fun rearmingTheSamePreviewReplacesTheAttemptButRedrawingPreservesIt() {
        for (form in ClipForm.entries) with(ClipRoute(form, small = false)) {
            tap("DESCRIPTION", "First change")
            when (form) {
                ClipForm.MOMENT -> Unit
                ClipForm.STRETCH -> tap("FROM", "Second change", "TO")
                ClipForm.REGION -> tap("Circle")
            }
            val old = delayedConfirmation()
            val shown = checkNotNull(answer.preview)
            val current = delayedConfirmation()
            findButton(checkNotNull(queue()()), "ARM")
            assertTrue(answer.preview === shown)
            old()
            assertEquals(0, confirmations)
            current()
            old()
            current()
            assertEquals(1, confirmations)
            assertEquals(shown.target, sent.single())
        }
    }

    @Test fun tapAndDragSendTheSameTargets() {
        for (form in ClipForm.entries) {
            val drag = ClipRoute(form)
            with(drag) {
                val strip = FilmStrip(clip)
                strip.drag(13.5f, 100f)
                strip.lift(player::seekTo)
                answer.present(player.frame(), player.state.value)
                when (form) {
                    ClipForm.MOMENT -> Unit
                    ClipForm.STRETCH -> {
                        answer.drag(Handle.FROM, 13.5f, 100f)
                        answer.lift()
                        answer.drag(Handle.TO, 68.5f, 100f)
                        answer.lift()
                    }
                    ClipForm.REGION -> answer.touch(.3f, .4f, ::hit)
                }
                assertTrue(answer.confirmed(checkNotNull(answer.preview), sent::add))
            }
            with(ClipRoute(form)) {
                repeat(13) { tap("NEXT") }
                when (form) {
                    ClipForm.MOMENT -> Unit
                    ClipForm.STRETCH -> tap("FROM", "DESCRIPTION", "Second change", "TO")
                    ClipForm.REGION -> tap("Circle")
                }
                tap("ARM", "CONFIRM")
                assertEquals(drag.sent.single(), sent.single())
            }
        }
    }

    @Test fun zoomAndArrowReachThePinchAndPanTransform() = with(ClipRoute(ClipForm.MOMENT)) {
        val other = ClipRoute(ClipForm.MOMENT).zoom
        other.onGesture(ImagePoint(200f, 150f), ImagePoint(100f, 0f), 1.5f)
        tap("ZOOM_IN", "RIGHT", "DOWN", "UP")
        assertEquals(other.scale, zoom.scale)
        assertEquals(other.offset, zoom.offset)
        tap("LEFT", "ZOOM_OUT")
        assertEquals(1f, zoom.scale)
        assertEquals(ImagePoint.Origin, zoom.offset)
    }

    @Test fun timeoutNavigationAndReplacedPreviewAllDisarm() = with(ClipRoute(ClipForm.MOMENT)) {
        tap("NEXT", "ARM")
        val expired = findButton(buttons(), "CONFIRM")
        now += 700
        expired.activate()
        tap("ARM", "PREVIOUS", "ARM")
        val changed = findButton(buttons(), "CONFIRM")
        answer.cancel()
        changed.activate()
        assertTrue(sent.isEmpty())
        tap("ARM")
        now += 699
        val valid = findButton(buttons(), "CONFIRM")
        valid.activate()
        valid.activate()
        assertEquals(1, sent.size)
    }

    @Test fun navigationDuringTheFirstPressDisarmsEvenWhenThePreviewSurvives() {
        for (action in listOf("DESCRIPTION", "ZOOM_IN")) with(ClipRoute(ClipForm.MOMENT, small = false)) {
            tap("DESCRIPTION", "First change")
            val first = findButton(buttons(), "ARM")
            val shown = checkNotNull(answer.preview)
            clock = {
                clock = { now }
                tap(action)
                now
            }
            first.activate()
            assertTrue(answer.preview === shown)
            assertTrue(buttons().none { it.name == "CONFIRM" })
            tap("ARM")
            assertTrue(sent.isEmpty())
            tap("CONFIRM")
            assertEquals(shown.target, sent.single())
        }
    }

    @Test fun aStaleFirstPressCannotShortenANestedArm() = with(ClipRoute(ClipForm.MOMENT)) {
        tap("NEXT")
        val first = findButton(buttons(), "ARM")
        val shown = checkNotNull(answer.preview)
        clock = {
            clock = { now }
            val sample = now
            now += 700
            tap("ARM")
            sample
        }
        first.activate()
        assertTrue(answer.preview === shown)
        assertTrue(sent.isEmpty())
        now += 699
        tap("CONFIRM")
        assertEquals(shown.target, sent.single())
    }

    @Test fun rebindingDuringTheFirstPressCannotArmTheReplacement() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.MOMENT, small)) {
            tap("DESCRIPTION", "First change")
            val stale = findButton(buttons(), "ARM")
            val shown = checkNotNull(answer.preview)
            clock = {
                clock = { now }
                findButton(buttons(), "ARM")
                now
            }
            stale.activate()
            assertTrue(answer.preview === shown)
            assertTrue(buttons().none { it.name == "CONFIRM" })
            tap("ARM", "CONFIRM")
            assertEquals(shown.target, sent.single())
        }
    }

    @Test fun rebindingDuringConfirmationRetiresOnlyTheOldPress() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.REGION, small)) {
            tap("DESCRIPTION", "First change", "Circle", "ARM")
            val stale = findButton(buttons(), "CONFIRM")
            val shown = checkNotNull(answer.preview)
            lateinit var fresh: ClipButton
            clock = {
                clock = { now }
                fresh = findButton(buttons(), "CONFIRM")
                now
            }
            stale.activate()
            assertTrue(answer.preview === shown)
            assertTrue(sent.isEmpty())
            now += 699
            fresh.activate()
            fresh.activate()
            assertEquals(shown.target, sent.single())
        }
    }

    @Test fun aStaleSecondPressCannotSendOrCancelANestedRearm() {
        for (sampleBefore in listOf(false, true)) with(ClipRoute(ClipForm.MOMENT, small = false)) {
            tap("DESCRIPTION", "First change", "ARM")
            val shown = checkNotNull(answer.preview)
            val stale = findButton(buttons(), "CONFIRM")
            now = 699
            clock = {
                clock = { now }
                val sample = now
                now = 700
                tap("ARM")
                if (sampleBefore) sample else now
            }
            stale.activate()
            assertTrue(answer.preview === shown)
            assertTrue(sent.isEmpty())
            now += 699
            tap("CONFIRM")
            assertEquals(shown.target, sent.single())
        }
    }
}
