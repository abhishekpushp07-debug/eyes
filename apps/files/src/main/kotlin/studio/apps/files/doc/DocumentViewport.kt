package studio.apps.files.doc

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch
import studio.ui.phone.media.ZoomState
import kotlin.math.ceil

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

// The column measures the action bar first. Offset only the part of its growth that would
// hide the chosen line, before the list is placed. Later scrolling belongs to the reader.
internal class DocumentPosition(
    private val list: LazyListState,
) {
    private var bounds: LayoutCoordinates? = null
    private var selected: LayoutCoordinates? = null
    private var height = NO_BAR

    val viewport = Modifier.onPlaced { bounds = it }
    val bar =
        Modifier.onSizeChanged { size ->
            val growth = size.height - height
            height = size.height
            if (growth <= NO_BAR) return@onSizeChanged
            val gap = remainingRoom() ?: return@onSizeChanged
            if (growth > gap) {
                val shift = ceil(growth - gap).toInt()
                list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset + shift)
            }
        }

    fun select(line: LayoutCoordinates?) {
        selected = line
    }

    // Lazy pages can reuse the same coordinates for an unrelated line.
    fun release(line: LayoutCoordinates?) {
        if (selected === line) selected = null
    }

    // Use and Confirm can have different heights. Never pull a scrolled-away line back into view.
    private fun remainingRoom(): Float? {
        val line = selected ?: return null
        val view = bounds ?: return null
        if (!line.isAttached || !view.isAttached || line.boundsInRoot().isEmpty) return null
        val bottom = view.localPositionOf(line, Offset.Zero.copy(y = line.size.height.toFloat())).y
        return view.size.height - bottom
    }
}

private const val NO_BAR = 0
