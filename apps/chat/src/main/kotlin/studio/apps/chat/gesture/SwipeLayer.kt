package studio.apps.chat.gesture

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.abs

private const val REST = 0f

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
    val side = if (target.outgoing) Alignment.CenterEnd else Alignment.CenterStart
    Box(
        modifier
            .onPlaced { layer.coordinates = it }
            .trackSwipe(
                target,
                layer,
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
    release: () -> Unit,
): Modifier =
    pointerInput(target, layer) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val gesture = target.reply
            val origin = layer.coordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
            gesture.begin(target.reserved(origin.positionInWindow().x + down.position.x))
            var cancelled = true
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.active(down.id) ?: break
                    val distance = change.position - down.position
                    val axis = gesture.move(distance.x / density, distance.y / density)
                    if (axis == SwipeAxis.LIST) break
                    if (axis == SwipeAxis.BUBBLE) {
                        layer.dragTo(gesture.shiftDp)
                        change.consume()
                    }
                    if (!change.pressed) {
                        cancelled = false
                        break
                    }
                }
            } finally {
                gesture.end(cancelled)
                release()
            }
        }
    }

private fun List<PointerInputChange>.active(id: PointerId): PointerInputChange? =
    singleOrNull()?.takeIf { it.id == id && !it.isConsumed }
