package studio.apps.chat.gesture

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import studio.apps.chat.PressBounds
import studio.apps.chat.rememberControlAction
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.abs

private const val REST = 0f
private const val HALF = 0.5f
private const val NO_PADDING = 0f

// Compose expands a short target equally on each side, even by a half pixel.
// Use its measured size so clipping a large photo does not create extra hit area.
internal fun LayoutCoordinates.expandedTouchBounds(minimum: Size): Rect {
    val bounds = boundsInRoot()
    if (bounds.isEmpty) return bounds
    val dx = (minimum.width - size.width).coerceAtLeast(NO_PADDING) * HALF
    val dy = (minimum.height - size.height).coerceAtLeast(NO_PADDING) * HALF
    return Rect(bounds.left - dx, bounds.top - dy, bounds.right + dx, bounds.bottom + dy)
}

internal val LocalSwipeRows = staticCompositionLocalOf<SwipeRows?> { null }

// Only start and finish invalidate the corners. Translation stays on the graphics layer.
@Stable
internal class SwipeRows {
    private val rows = mutableStateListOf<LayoutCoordinates>()
    private val corners = mutableMapOf<Rect, MutableState<Any>>()
    val active get() = rows.toList()

    fun start(row: LayoutCoordinates): () -> Unit {
        rows.add(row)
        for ((bounds, token) in corners) {
            if (row.crosses(bounds)) token.value = Any()
        }
        return { rows.remove(row) }
    }

    fun watch(
        button: Rect,
        token: MutableState<Any>,
    ) {
        corners[button] = token
    }

    fun forget(button: Rect) {
        corners.remove(button)
    }

    fun crosses(button: Rect): Boolean = rows.any { it.crosses(button) }

    private fun LayoutCoordinates.crosses(button: Rect): Boolean {
        if (!isAttached) return false
        val bounds = expandedTouchBounds(button.size)
        return !bounds.isEmpty && bounds.top < button.bottom && bounds.bottom > button.top
    }
}

@Stable
internal class SwipeLayer {
    private val drag = mutableFloatStateOf(REST)
    private val release = Animatable(REST)
    private var returning: Job? = null
    private val springing = mutableStateOf(false)
    var coordinates by mutableStateOf<LayoutCoordinates?>(null)

    val offset: Float get() = if (springing.value) release.value else drag.floatValue

    fun dragTo(dp: Float) {
        returning?.cancel()
        springing.value = false
        drag.floatValue = dp
    }

    fun afterReturn(done: (() -> Unit)?) {
        if (done == null) return
        val animation = returning
        if (animation == null) done() else animation.invokeOnCompletion { done() }
    }

    fun reset(
        scope: kotlinx.coroutines.CoroutineScope,
        spec: FiniteAnimationSpec<Float> = MotionTokens.Default.bubbleIn.spec,
    ) {
        val distance = drag.floatValue
        if (distance == REST) return
        drag.floatValue = REST
        returning =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                release.snapTo(distance)
                springing.value = true
                release.animateTo(REST, spec)
            }
    }
}

@Stable
internal data class SwipeTarget(
    val reply: SwipeReply,
    val outgoing: Boolean,
    val reserved: (Float) -> Boolean,
)

@Composable
internal fun swipeReply(
    target: SwipeTarget,
    glyph: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    layer: SwipeLayer = remember { SwipeLayer() },
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val motion = Studio.motion
    // Track the stationary row, not the layer translated by the swipe itself.
    val press = remember { PressBounds() }
    val side = if (target.outgoing) Alignment.CenterEnd else Alignment.CenterStart
    Box(
        modifier
            .then(press.modifier)
            .onPlaced { layer.coordinates = it }
            .trackSwipe(
                target,
                layer,
                LocalSwipeRows.current,
                rememberControlAction { press.accepts() },
            ) { if (motion.reduced) layer.dragTo(REST) else layer.reset(scope, motion.bubbleIn.spec) },
        contentAlignment = side,
    ) {
        Box(Modifier.graphicsLayer { alpha = abs(layer.offset) / MAX_SWIPE_DP }) { glyph() }
        Box(Modifier.graphicsLayer { translationX = layer.offset.dp.toPx() }) { content() }
    }
}

private fun Modifier.trackSwipe(
    target: SwipeTarget,
    layer: SwipeLayer,
    rows: SwipeRows?,
    current: () -> Boolean,
    release: () -> Unit,
): Modifier =
    pointerInput(target, layer, rows, current) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val gesture = target.reply
            val origin = layer.coordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
            gesture.begin(target.reserved(origin.positionInWindow().x + down.position.x))
            var finish: (() -> Unit)? = null
            var released = false
            try {
                while (!released) {
                    val change = awaitPointerEvent().changes.active(down.id, current) ?: break
                    val distance = change.position - down.position
                    val axis = gesture.move(distance.x / density, distance.y / density)
                    if (axis == SwipeAxis.LIST) break
                    if (axis == SwipeAxis.BUBBLE) {
                        finish = finish ?: rows?.start(origin)
                        layer.dragTo(gesture.shiftDp)
                        change.consume()
                    }
                    released = !change.pressed
                }
            } finally {
                // The lazy list may have cached this row and placed it again during the drag.
                gesture.end(cancelled = !released || !current())
                release()
                layer.afterReturn(finish)
            }
        }
    }

private fun List<PointerInputChange>.active(
    id: PointerId,
    current: () -> Boolean,
): PointerInputChange? = singleOrNull()?.takeIf { it.id == id && !it.isConsumed && current() }
