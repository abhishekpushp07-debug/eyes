package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.IntOffset
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EdgePlacementTest : EdgePlacementFixture() {
    private enum class Move { DOWN, ROUND_TRIP, CLIPPED }

    private enum class Probe { HELD, IMMEDIATE, DELAYED }

    @Test
    fun revealStopsAtTheOppositeEdgeWhenThePhotoIsTallerThanTheVisibleHistory() =
        checkPlacement(74f) { label, source ->
            val root = Rect(0f, 0f, width.toFloat(), height.toFloat())
            shift.value = IntOffset(0, height - timelineNode().boundsInRoot.top.toInt() - 180)
            settleChat(36)
            assertEquals(209, source.size.height)
            assertEquals(74f, source.boundsInRoot().intersect(root).height)
            val target = corner(label)
            val hit = target.touchBoundsInRoot
            assertEquals(hit, hit.intersect(root))
            assertTrue(hit.height >= 48f && hit.width >= 48f)
            val saved = checkNotNull(target.config[SemanticsActions.OnClick].action)
            TimelineFinger(this, hit.center).lift()
            settleChat(36)
            assertEquals(180f, source.boundsInRoot().intersect(root).height)
            assertFalse(saved())
            assertTrue(corners(label).isEmpty())
        }

    @Test
    fun tapRevealsTheClippedPhotoAtTheNewOrigin() = checkOrigin(Move.DOWN)

    @Test
    fun returningToTheSameOriginDoesNotReviveTheOldAction() = checkOrigin(Move.ROUND_TRIP)

    @Test
    fun bothTheButtonAndTheRevealedPhotoFitInsideTheRoot() = checkOrigin(Move.CLIPPED)

    @Test
    fun swipingTheClippedPhotoRetiresItsCornerUntilCancel() = checkCancel(72f, Probe.HELD)

    @Test
    fun shortSwipeRejectsTheOldPressBeforeTheNextFrame() = checkCancel(20f, Probe.IMMEDIATE)

    @Test
    fun longSwipeRejectsTheOldPressBeforeTheNextFrame() = checkCancel(72f, Probe.IMMEDIATE)

    @Test
    fun shortSwipeRejectsTheFirstOldPressAfterRest() = checkCancel(20f, Probe.DELAYED)

    @Test
    fun longSwipeRejectsTheFirstOldPressAfterRest() = checkCancel(72f, Probe.DELAYED)

    @Test
    fun aLargerMediaStripStillOffersAFullTargetForClippedChildren() =
        checkPlacement(74f) { label, source ->
            val saved = checkNotNull(corner(label).config[SemanticsActions.OnClick].action)
            val scroll = checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
            assertTrue(scroll(0f, 1f))
            settleChat(36)
            assertEquals(75f, source.boundsInRoot().height)
            assertFalse(saved())
            pressCorner(label, source)
            assertTrue(corners(label).isEmpty())
        }

    private fun checkCancel(
        distance: Float,
        probe: Probe,
    ) = checkPlacement { label, source ->
        val history = timelineNode().boundsInRoot
        val slice = source.boundsInRoot()
        val button = corner(label)
        val old = checkNotNull(button.config[SemanticsActions.OnClick].action)
        val hit = button.touchBoundsInRoot
        assertEquals(61f, hit.left - slice.right)
        val checkLower = trackLowerCorner(label, history.bottom)
        val down = SystemClock.uptimeMillis()
        touch(down, MotionEvent.ACTION_DOWN, slice.center)
        settleChat(1)
        val steps = if (probe == Probe.HELD) listOf(61f, 62f, distance) else listOf(distance)
        for (dx in steps) {
            touch(down, MotionEvent.ACTION_MOVE, slice.center + Offset(dx, 0f))
            if (probe != Probe.DELAYED) assertFalse(old(), "Old corner accepted a press during a $dx px swipe")
            if (probe != Probe.HELD) continue
            repeat(3) {
                settleChat(1)
                assertEquals(history, timelineNode().boundsInRoot)
                assertEquals(slice.translate(dx, 0f), source.boundsInRoot())
                assertTrue(corners(label).isEmpty(), "Corner still present at $dx px")
                assertFalse(old())
                checkLower()
            }
        }
        touch(down, MotionEvent.ACTION_CANCEL, slice.center + Offset(distance, 0f))
        if (probe == Probe.IMMEDIATE) assertFalse(old(), "Old corner accepted a press right after cancel")
        settleChat(12)
        assertFalse(old(), "Old corner accepted a press after settling")
        assertEquals(history, timelineNode().boundsInRoot)
        assertEquals(slice, source.boundsInRoot())
        val fresh = corner(label)
        assertEquals(hit, fresh.touchBoundsInRoot)
        assertNotSame(old, fresh.config[SemanticsActions.OnClick].action)
        checkLower()
        pressCorner(label, source, useAction = probe != Probe.HELD)
    }

    private fun checkOrigin(move: Move) =
        checkPlacement { label, source ->
            moveHost(label, source, move)
            pressCorner(label, source, clipped = move == Move.CLIPPED, useAction = move == Move.ROUND_TRIP)
        }

    private fun ComposeView.moveHost(
        label: String,
        source: LayoutCoordinates,
        move: Move,
    ) {
        val history = timelineNode().boundsInRoot
        val slice = source.boundsInRoot()
        val old = checkNotNull(corner(label).config[SemanticsActions.OnClick].action)
        // This parent does not clip. Compose can report a full target outside the physical root.
        val delta =
            if (move == Move.CLIPPED) {
                IntOffset(width - history.right.toInt() + 29, -history.top.toInt() - 19)
            } else {
                IntOffset(0, 64)
            }
        shift.value = delta
        settleChat(1)
        assertEquals(history.translate(delta.x.toFloat(), delta.y.toFloat()), timelineNode().boundsInRoot)
        assertEquals(slice.translate(delta.x.toFloat(), delta.y.toFloat()), source.boundsInRoot())
        assertFalse(old())
        if (move == Move.ROUND_TRIP) {
            shift.value = IntOffset.Zero
            settleChat(12)
            assertEquals(slice, source.boundsInRoot())
            assertFalse(old())
        }
    }
}
