package studio.ui.phone

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import studio.ui.phone.media.ImagePoint
import studio.ui.phone.media.ZoomState
import kotlin.test.Test
import kotlin.test.assertEquals

internal class DocumentZoomTest {
    @Test
    fun doubleTapAndPinchUseTheSameBoundsOnAnUncroppedPage() {
        val size = IntSize(WIDTH, HEIGHT)
        val state = ZoomState(size, size)
        val cursor = Offset(WIDTH / HALF, HEIGHT / HALF)
        state.doubleTap(cursor)
        assertEquals(DOUBLE, state.layer.scale)
        state.onGesture(cursor, Offset.Zero, DOUBLE)
        assertEquals(MAXIMUM, state.layer.scale)
        state.finish(state.settle(Velocity.Zero))
        state.doubleTap(cursor)
        assertEquals(FIT, state.layer.scale)
        assertEquals(ImagePoint.Origin, state.layer.offset)
    }

    private companion object {
        const val WIDTH = 420
        const val HEIGHT = 594
        const val HALF = 2f
        const val DOUBLE = 2f
        const val MAXIMUM = 3f
        const val FIT = 1f
    }
}
