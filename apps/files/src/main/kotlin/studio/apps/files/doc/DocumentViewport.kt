package studio.apps.files.doc

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch
import studio.ui.phone.media.ZoomState

internal class DocumentViewport(
    size: IntSize,
) {
    val zoom = ZoomState(size, size)
    private var point = Offset.Zero

    // Observe before the drawing transform. The line still owns tap, double tap and long press.
    val taps =
        Modifier.pointerInput(this) {
            awaitEachGesture {
                point = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position
            }
        }

    fun doubleTap() = zoom.doubleTap(point)
}

@Composable
internal fun searchHit(query: String?): Modifier {
    if (query == null) return Modifier
    val bring = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(bring, query) {
        withFrameNanos {}
        bring.bringIntoView()
    }
    return remember(bring, query) {
        var window = IntSize.Zero
        var visible = false
        Modifier.bringIntoViewRequester(bring).onGloballyPositioned { line ->
            val size = line.findRootCoordinates().size
            // Resize may clip a previously visible hit. Leave a reader who scrolled away in place.
            if (visible && size != window) {
                // The list scrolls by the requested extent, while zoom is applied only at draw time.
                val end = Offset(line.size.width.toFloat(), line.size.height.toFloat())
                val extent = line.localToRoot(end) - line.localToRoot(Offset.Zero)
                scope.launch { bring.bringIntoView(Rect(Offset.Zero, extent)) }
            }
            window = size
            visible = !line.boundsInRoot().isEmpty
        }
    }
}
