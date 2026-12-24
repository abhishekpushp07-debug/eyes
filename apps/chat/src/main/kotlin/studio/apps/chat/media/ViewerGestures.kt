package studio.apps.chat.media

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs

private const val NORMAL = 1f
private const val ONE_FINGER = 1

internal data class ViewerLayer(
    val scale: Float,
    val offset: ImagePoint,
    val opacity: Float,
)

@Stable
internal class ZoomState(
    val contentSize: IntSize,
    val viewport: IntSize,
) {
    val geometry = ZoomGeometry(contentSize.asPoint(), viewport.asPoint())
    var layer by mutableStateOf(snapshot())
        private set

    fun onGesture(
        centroid: Offset,
        pan: Offset,
        zoom: Float,
    ) {
        geometry.onGesture(centroid.asPoint(), pan.asPoint(), zoom)
        layer = snapshot()
    }

    fun doubleTap(point: Offset) {
        geometry.doubleTap(point.asPoint())
        layer = snapshot()
    }

    fun settle(velocity: Velocity): SettleTarget = geometry.settle(ImagePoint(velocity.x, velocity.y))

    fun finish(target: SettleTarget) {
        geometry.finish(target)
        layer = snapshot()
    }

    private fun snapshot() = ViewerLayer(geometry.scale, geometry.translation, geometry.backdropAlpha)

    private fun Offset.asPoint() = ImagePoint(x, y)

    private fun IntSize.asPoint() = ImagePoint(width.toFloat(), height.toFloat())
}

internal fun Modifier.photoGestures(
    state: ZoomState,
    close: () -> Unit,
    tap: (Offset) -> Unit,
): Modifier =
    pointerInput(state, tap) {
        detectTapGestures(onTap = tap, onDoubleTap = state::doubleTap)
    }.pointerInput(state, close) {
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false)
            val velocity = VelocityTracker()
            var delta = Offset.Zero
            var active = false
            do {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == first.id } ?: break
                velocity.addPosition(change.uptimeMillis, change.position)
                val pan = event.calculatePan()
                delta += pan
                val multiTouch = event.changes.size > ONE_FINGER
                when (dragIntent(active, multiTouch, delta, viewConfiguration.touchSlop, state.geometry.scale)) {
                    DragIntent.WAIT -> continue
                    DragIntent.PAGE -> break
                    DragIntent.TRANSFORM -> active = true
                }
                val centroid = event.calculateCentroid(useCurrent = false)
                state.onGesture(centroid, pan, event.calculateZoom())
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
            state.release(active, velocity, close)
        }
    }

private fun ZoomState.release(
    active: Boolean,
    velocity: VelocityTracker,
    close: () -> Unit,
) {
    if (!active) return
    val target = settle(velocity.calculateVelocity())
    if (target.dismiss) close() else finish(target)
}

private enum class DragIntent { WAIT, PAGE, TRANSFORM }

private fun dragIntent(
    active: Boolean,
    multiTouch: Boolean,
    delta: Offset,
    slop: Float,
    scale: Float,
): DragIntent =
    when {
        active || multiTouch -> DragIntent.TRANSFORM
        delta.getDistance() < slop -> DragIntent.WAIT
        scale == NORMAL && abs(delta.x) > abs(delta.y) -> DragIntent.PAGE
        else -> DragIntent.TRANSFORM
    }
