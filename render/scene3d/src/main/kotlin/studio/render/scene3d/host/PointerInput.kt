package studio.render.scene3d.host

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import studio.render.scene3d.api.PlaceViewer
import studio.render.scene3d.api.SceneViewer
import studio.render.scene3d.api.Viewer3d
import studio.render.scene3d.camera.PlacePictures

/** Only the renderer consumes motion. No Compose state is read or written while dragging. */
public fun Modifier.viewerGestures(
    viewer: Viewer3d,
    reduceMotion: Boolean,
    onPick: suspend (Float, Float) -> Unit,
): Modifier =
    sceneGestures(viewer, reduceMotion, onPick) { space, pick -> SurfaceTarget(viewer, viewer::orbit, space, pick) }

/** The same hand in a place: one finger turns, a pinch steps in and out, a double tap looks straight ahead again. */
public fun Modifier.placeGestures(
    viewer: PlaceViewer,
    reduceMotion: Boolean,
    onPick: suspend (Float, Float) -> Unit,
): Modifier =
    sceneGestures(viewer, reduceMotion, onPick) { space, pick -> SurfaceTarget(viewer, viewer::turn, space, pick) }

/** And in a place that is shown in pictures. Everything is in pixels of the picture on the screen. */
public fun Modifier.placeGestures(
    pictures: PlacePictures,
    reduceMotion: Boolean,
    onPick: suspend (Float, Float) -> Unit,
): Modifier = sceneGestures(pictures, reduceMotion, onPick) { _, pick -> PictureTarget(pictures, pick) }

private fun Modifier.sceneGestures(
    viewer: Any,
    reduceMotion: Boolean,
    onPick: suspend (Float, Float) -> Unit,
    aim: (GestureSpace, (Float, Float) -> Unit) -> GestureTarget,
): Modifier =
    pointerInput(viewer, reduceMotion, onPick) {
        coroutineScope {
            var previous: GestureSpace? = null
            var detector: ViewerGestures? = null
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (down.isConsumed) return@awaitEachGesture
                val space = gestureSpace()
                if (space != previous) {
                    detector?.cancel()
                    val target = aim(space) { x, y -> launch { onPick(x, y) } }
                    detector = ViewerGestures(target, space, reduceMotion)
                    previous = space
                }
                val input = checkNotNull(detector)
                input.down(down.position.x.toDouble(), down.position.y.toDouble(), down.uptimeMillis)
                val up = handleUntilUp(input) ?: return@awaitEachGesture
                if (input.awaitingTap) {
                    launch {
                        delay(space.doubleTapMs)
                        input.expire(up + space.doubleTapMs)
                    }
                }
            }
        }
    }

private suspend fun AwaitPointerEventScope.handleUntilUp(input: ViewerGestures): Long? {
    while (true) {
        val event = awaitPointerEvent()
        if (event.changes.any { it.isConsumed }) {
            input.cancel()
            return null
        }
        val time = event.changes.first().uptimeMillis
        val pressed = event.changes.any { it.pressed }
        val handled = if (pressed) input.track(event) else input.up(time)
        if (handled) event.changes.forEach { it.consume() }
        if (!pressed) return time
    }
}

private fun AwaitPointerEventScope.gestureSpace(): GestureSpace =
    GestureSpace(
        size.width.toDouble(),
        size.height.toDouble(),
        density.toDouble(),
        viewConfiguration.touchSlop.toDouble(),
        viewConfiguration.doubleTapTimeoutMillis,
    )

private fun ViewerGestures.track(event: PointerEvent): Boolean {
    val first = event.changes.first { it.pressed }
    val second = event.changes.firstOrNull { it.pressed && it.id != first.id }
    return if (second == null) {
        move(first.position.x.toDouble(), first.position.y.toDouble(), first.uptimeMillis)
    } else {
        pinch((first.position - second.position).getDistance().toDouble())
    }
}

/** Touch coordinates use layout pixels. The backing surface may have a much smaller viewport. */
private class SurfaceTarget(
    private val viewer: SceneViewer,
    private val turn: (Float, Float) -> Unit,
    private val space: GestureSpace,
    private val onPick: (Float, Float) -> Unit,
) : GestureTarget {
    private fun scaledX(x: Double) = (x * viewer.width / space.width).toFloat()

    private fun scaledY(y: Double) = (y * viewer.height / space.height).toFloat()

    override fun orbit(
        dx: Double,
        dy: Double,
    ) = turn(scaledX(dx), scaledY(dy))

    override fun release(
        yawSpeed: Double,
        pitchSpeed: Double,
    ) = viewer.release(yawSpeed.toFloat(), pitchSpeed.toFloat())

    override fun zoom(factor: Double) = viewer.zoom(factor.toFloat())

    override fun reset(animated: Boolean) = viewer.reset()

    override fun pick(
        x: Double,
        y: Double,
    ) = onPick(scaledX(x), scaledY(y))

    // Viewer commands mark their own loop dirty, including commands from accessibility services.
    override fun invalidate() = Unit
}

private class PictureTarget(
    private val pictures: PlacePictures,
    private val onPick: (Float, Float) -> Unit,
) : GestureTarget {
    override fun orbit(
        dx: Double,
        dy: Double,
    ) = pictures.turn(dx.toFloat(), dy.toFloat())

    override fun release(
        yawSpeed: Double,
        pitchSpeed: Double,
    ) = pictures.release(yawSpeed.toFloat(), pitchSpeed.toFloat())

    override fun zoom(factor: Double) = pictures.zoom(factor.toFloat())

    override fun reset(animated: Boolean) = pictures.reset()

    override fun pick(
        x: Double,
        y: Double,
    ) = onPick(x.toFloat(), y.toFloat())

    override fun invalidate() = Unit
}
