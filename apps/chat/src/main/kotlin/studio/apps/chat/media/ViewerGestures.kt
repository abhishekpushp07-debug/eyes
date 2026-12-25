package studio.apps.chat.media

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.abs

private const val NORMAL = 1f
private const val ONE_FINGER = 1

internal fun Modifier.photoGestures(
    state: ZoomState,
    close: () -> Unit,
    tap: (Offset) -> Unit,
    glide: ViewerGlide,
): Modifier =
    pointerInput(glide, tap) {
        detectTapGestures(onTap = tap, onDoubleTap = glide::doubleTap)
    }.pointerInput(state, glide, close) {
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
                when (event.dragIntent(active, delta, viewConfiguration.touchSlop, state.geometry.scale)) {
                    DragIntent.WAIT -> continue
                    DragIntent.PAGE -> break
                    DragIntent.TRANSFORM -> active = true
                }
                glide.hold()
                val centroid = event.calculateCentroid(useCurrent = false)
                state.onGesture(centroid, pan, event.calculateZoom())
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
            state.release(active, velocity, close, glide)
        }
    }

private fun ZoomState.release(
    active: Boolean,
    velocity: VelocityTracker,
    close: () -> Unit,
    glide: ViewerGlide,
) {
    if (!active) return
    val target = settle(velocity.calculateVelocity())
    if (target.dismiss) close() else glide.finish(target)
}

private enum class DragIntent { WAIT, PAGE, TRANSFORM }

private fun PointerEvent.dragIntent(
    active: Boolean,
    delta: Offset,
    slop: Float,
    scale: Float,
): DragIntent =
    when {
        active || changes.size > ONE_FINGER -> DragIntent.TRANSFORM

        // A scrolling child owns the drag it accepted before the image started moving.
        changes.any { it.isConsumed } -> DragIntent.PAGE

        delta.getDistance() < slop -> DragIntent.WAIT

        scale == NORMAL && abs(delta.x) > abs(delta.y) -> DragIntent.PAGE

        else -> DragIntent.TRANSFORM
    }
