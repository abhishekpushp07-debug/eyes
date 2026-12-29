package studio.apps.evidence

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.apps.evidence.clip.ClipButton
import studio.apps.evidence.clip.ClipForm
import studio.apps.evidence.clip.FilmStrip
import studio.apps.evidence.clip.Handle
import studio.ui.phone.media.ImagePoint

class ClipTwinsTest {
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
