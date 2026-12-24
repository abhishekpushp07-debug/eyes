package studio.apps.chat

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import studio.apps.chat.media.ImagePoint
import studio.apps.chat.media.ZoomGeometry
import studio.apps.chat.media.ZoomState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Pixel coordinates in these geometry fixtures are the inputs and expected values.
@Suppress("MagicNumber")
class ZoomStateTest {
    private val frame = ImagePoint(400f, 400f)
    private val origin = ImagePoint.Origin

    @Test
    fun gestureAndGeometryChangesPublishTheSameDrawLayer() {
        val size = IntSize(400, 400)
        val state = ZoomState(size, size)
        val fit = state.layer
        state.doubleTap(Offset(100f, 100f))
        assertEquals(2f, state.layer.scale)
        assertEquals(state.geometry.translation, state.layer.offset)
        state.geometry.doubleTap(origin)
        assertEquals(fit, state.layer)
        state.onGesture(Offset.Zero, Offset(0f, 100f), 1f)
        assertEquals(0.75f, state.layer.opacity)
        assertEquals(ImagePoint(0f, 100f), state.layer.offset)
    }

    @Test
    fun pinchKeepsTheImagePointUnderTheMovingFingers() {
        val state = ZoomGeometry(frame, frame)
        val anchor = ImagePoint(250f, 180f)
        val pan = ImagePoint(20f, 10f)
        state.onGesture(anchor, pan, 2.5f)
        val after = state.center + state.offset + (anchor - state.center) * state.scale
        assertEquals(anchor + pan, after)
        state.onGesture(anchor + pan, origin, 5f)
        assertEquals(3f, state.scale)
    }

    @Test
    fun pinchDuringDismissalKeepsTheVisiblePointUnderTheMovingFingers() {
        val state = ZoomGeometry(frame, frame)
        state.onGesture(state.center, ImagePoint(0f, 40f), 1f)
        val anchor = ImagePoint(220f, 180f)
        val imagePoint = anchor - state.center - state.translation
        val pan = ImagePoint(5f, 10f)
        state.onGesture(anchor, pan, 2f)
        assertEquals(anchor + pan, state.center + state.translation + imagePoint * state.scale)
        assertEquals(0f, state.dismissal)
        assertEquals(1f, state.backdropAlpha)
        assertFalse(state.settle(origin).dismiss)
    }

    @Test
    fun pinchFromARubberBandUsesTheDisplayedPositionOnce() {
        val state = ZoomGeometry(frame, frame)
        state.onGesture(state.center, origin, 2f)
        state.onGesture(state.center, ImagePoint(218f, 0f), 1f)
        val before = state.translation
        assertTrue(before.x > state.offset.x)
        state.onGesture(state.center, origin, 1.5f)
        assertEquals(before * 1.5f, state.offset)
        assertEquals(state.offset, state.translation)
    }

    @Test
    fun fitClampsPanAndFlingIncludingLetterboxing() {
        for (zoom in listOf(1f, 2f, 3f)) {
            val state = ZoomGeometry(ImagePoint(800f, 400f), frame)
            state.onGesture(state.center, origin, zoom)
            state.onGesture(state.center, ImagePoint(5000f, -5000f), 1f)
            assertEquals((zoom - 1f) * 200f, state.offset.x)
            assertEquals(-(100f * zoom - 200f).coerceAtLeast(0f), state.offset.y, 0.001f)
            if (zoom > 1f) {
                val target = state.settle(ImagePoint(30000f, -30000f))
                assertFalse(target.dismiss)
                assertEquals(state.offset, target.offset)
                state.finish(target)
                assertEquals(target.offset, state.translation)
            }
        }
    }

    @Test
    fun doubleTapTogglesAtTheChosenPointAndDismissRequiresAnActualDrag() {
        val state = ZoomGeometry(frame, frame)
        val point = ImagePoint(100f, 300f)
        state.doubleTap(point)
        assertEquals(2f, state.scale)
        assertEquals(ImagePoint(100f, -100f), state.offset)
        state.doubleTap(point)
        assertEquals(1f, state.scale)
        assertEquals(origin, state.offset)
        assertFalse(state.settle(ImagePoint(0f, 5000f)).dismiss)
        state.onGesture(point, ImagePoint(0f, -20f), 1f)
        assertFalse(state.settle(origin).dismiss)
        assertTrue(state.settle(ImagePoint(0f, -600f)).dismiss)
        state.onGesture(point, ImagePoint(0f, -120f), 1f)
        assertTrue(state.settle(origin).dismiss)
        assertTrue(state.backdropAlpha in 0f..0.9f)
        state.onGesture(point, origin, Float.NaN)
        assertEquals(1f, state.scale)
    }
}
