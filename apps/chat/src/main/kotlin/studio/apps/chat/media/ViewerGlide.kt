package studio.apps.chat.media

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.exp

private const val START = 0f
private const val REACHED = 1f
private const val FIT = 1f
private const val ZOOM_MS = 260

// The goal of a push lies as far as its speed goes in 160 ms. Three times that long is the way there.
private const val PUSH_MS = 480
private const val DECAY = 3f

@Composable
internal fun rememberGlide(state: ZoomState): ViewerGlide = rememberGlides(remember(state) { listOf(state) }).single()

@Composable
internal fun rememberGlides(states: List<ZoomState>): List<ViewerGlide> {
    val scope = rememberCoroutineScope()
    val still = Studio.reduceMotion
    return remember(states, still) { states.map { ViewerGlide(it, scope, still) } }
}

/** The geometry is at its goal at once, only the picture that is seen follows it. */
@Stable
internal class ViewerGlide(
    private val state: ZoomState,
    private val scope: CoroutineScope,
    private val still: Boolean,
) {
    private class Run(
        val from: ViewerLayer,
    ) {
        val part = Animatable(START)
    }

    private var run by mutableStateOf<Run?>(null)
    val moving: Boolean get() = run != null
    val layer: ViewerLayer get() = run?.let { it.from.towards(state.layer, it.part.value) } ?: state.layer

    fun doubleTap(point: Offset) = follow(MotionTokens.timed(ZOOM_MS)) { state.doubleTap(point) }

    /** The picture leaves the finger with the finger's own speed and slows down. */
    fun finish(target: SettleTarget) =
        follow(MotionTokens.timed(PUSH_MS, easing = { (REACHED - exp(-DECAY * it)) / (REACHED - exp(-DECAY)) })) {
            state.finish(target)
        }

    /** A new push begins where the picture is seen, not at the goal of the last one. */
    fun hold() {
        val seen = layer
        if (!moving || seen.scale == FIT || seen.scale != state.layer.scale) return
        run = null
        state.finish(SettleTarget(seen.offset, dismiss = false))
    }

    private fun follow(
        spec: AnimationSpec<Float>,
        change: () -> Unit,
    ) {
        val seen = layer
        change()
        if (still || seen == state.layer) {
            run = null
            return
        }
        val next = Run(seen)
        run = next
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            next.part.animateTo(REACHED, spec)
            if (run === next) run = null
        }
    }
}

private fun ViewerLayer.towards(
    goal: ViewerLayer,
    part: Float,
) = ViewerLayer(
    scale + (goal.scale - scale) * part,
    offset + (goal.offset - offset) * part,
    opacity + (goal.opacity - opacity) * part,
)
