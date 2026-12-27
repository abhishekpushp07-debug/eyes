package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.Body
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EdgeNeighborTest : EdgePlacementFixture() {
    @Test
    fun expandedHitCrossesTheCornerWhileThePaintStaysClear() = checkOverlap(1.3f, "0".repeat(24), 4f)

    @Test
    fun halfAPixelOfOverlapStillRetiresTheCorner() = checkOverlap(1.85f, "0".repeat(18), 0.5f)

    private fun checkOverlap(
        scale: Float,
        text: String,
        overlap: Float,
    ) = checkPlacement(47f, Body.Text(text), scale) { label, source ->
        val history = timelineNode().boundsInRoot
        val slice = source.boundsInRoot()
        val initial = corner(label)
        val hit = initial.touchBoundsInRoot
        val old = checkNotNull(initial.config[SemanticsActions.OnClick].action)
        val lower = trackLowerCorner(label, history.bottom)
        val bubble = messageNode(text).boundsInRoot
        assertEquals(1f, bubble.top - hit.bottom)
        swipeNeighbor(text) { dx, touch ->
            assertEquals(overlap, hit.bottom - touch.top)
            assertEquals(history, timelineNode().boundsInRoot)
            assertEquals(slice, source.boundsInRoot())
            assertFalse(bubble.translate(dx, 0f).overlaps(hit))
            assertEquals(dx == 72f, touch.overlaps(hit))
            assertTrue(corners(label).isEmpty())
            assertFalse(old())
            lower()
        }
        assertEquals(slice, source.boundsInRoot())
        assertFalse(old())
        val fresh = corner(label)
        assertEquals(hit, fresh.touchBoundsInRoot)
        assertNotSame(old, fresh.config[SemanticsActions.OnClick].action)
        lower()
        pressCorner(label, source)
    }

    @Test
    fun touchingTheBoundaryDoesNotRetireOrBlockTheCorner() {
        val text = "0".repeat(17)
        checkPlacement(47f, Body.Text(text), 1.9f) { label, source ->
            val initial = corner(label)
            val hit = initial.touchBoundsInRoot
            val press = checkNotNull(initial.config[SemanticsActions.OnClick].action)
            val lower = trackLowerCorner(label, timelineNode().boundsInRoot.bottom)
            swipeNeighbor(
                text,
                beforeCancel = { assertTrue(press(), "Boundary contact blocked a clear press") },
            ) { dx, touch ->
                assertEquals(hit.bottom, touch.top)
                assertEquals(dx == 72f, touch.right > hit.left)
                val current = corner(label)
                assertEquals(initial.id, current.id)
                assertSame(press, current.config[SemanticsActions.OnClick].action)
                lower()
            }
            settleChat(24)
            assertNoQuote()
            assertEquals(209f, source.boundsInRoot().height)
            assertFalse(press())
        }
    }

    private fun ComposeView.swipeNeighbor(
        text: String,
        beforeCancel: () -> Unit = {},
        inspect: (Float, Rect) -> Unit,
    ) {
        val node = messageNode(text)
        val paint = node.boundsInRoot
        val band = node.touchBoundsInRoot
        assertTrue(paint.height < 48f && band.height == 48f)
        val down = SystemClock.uptimeMillis()
        touch(down, MotionEvent.ACTION_DOWN, paint.center)
        settleChat(1)
        for (dx in listOf(20f, 72f)) {
            touch(down, MotionEvent.ACTION_MOVE, paint.center + Offset(dx, 0f))
            repeat(4) {
                settleChat(1)
                val current = messageNode(text)
                assertEquals(paint.translate(dx, 0f), current.boundsInRoot)
                assertEquals(band.translate(dx, 0f), current.touchBoundsInRoot)
                inspect(dx, current.touchBoundsInRoot)
            }
        }
        beforeCancel()
        touch(down, MotionEvent.ACTION_CANCEL, paint.center + Offset(72f, 0f))
        settleChat(12)
    }
}
