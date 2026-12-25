package studio.ui.kit.components

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import studio.ui.kit.components.SheetMotion.Companion.OPEN

internal fun shouldDismiss(
    fraction: Float,
    velocityInHeights: Float,
): Boolean =
    when {
        velocityInHeights >= FLING -> true
        velocityInHeights <= -FLING -> false
        else -> fraction > THRESHOLD
    }

private const val FLING = 1.5f
private const val THRESHOLD = 0.4f

/** Progress always measures the fraction of the current sheet height below the viewport. */
internal class SheetMotion(
    private val scope: CoroutineScope,
    private val spec: FiniteAnimationSpec<Float>,
    slide: Boolean,
) {
    private var height = CLOSED
    var fraction by mutableFloatStateOf(if (slide) CLOSED else OPEN)
        private set
    private var settling: Job? = null

    companion object {
        const val OPEN = 0f
        const val CLOSED = 1f
    }

    fun stop() {
        settling?.cancel()
    }

    fun follow(progress: Float) {
        settling?.cancel()
        fraction = progress.coerceIn(OPEN, CLOSED)
    }

    fun gestures(
        visible: Boolean,
        release: (Float) -> Unit,
    ): SheetDrag {
        val panel = Modifier.onSizeChanged { height = it.height.toFloat().coerceAtLeast(CLOSED) }
        val state = DraggableState { shift(it) }
        // A hidden picker stays measured. Detaching a live drag would release it against the old window.
        val grip = Modifier.draggable(state, Orientation.Vertical, enabled = visible, onDragStopped = { release(it) })
        return SheetDrag(panel.nestedScroll(SheetPull(this, release)), grip)
    }

    fun shift(delta: Float): Float {
        val before = fraction
        follow(before + delta / height)
        return (fraction - before) * height
    }

    fun release(
        pixels: Float,
        immediate: Boolean,
        close: () -> Unit,
    ) {
        val velocity = pixels / height
        val dismiss = shouldDismiss(fraction, velocity)
        when {
            immediate -> if (dismiss) close() else follow(OPEN)
            dismiss -> settle(CLOSED, velocity, done = close)
            else -> settle(OPEN, velocity)
        }
    }

    fun settle(
        target: Float,
        velocity: Float = OPEN,
        animation: FiniteAnimationSpec<Float> = spec,
        done: () -> Unit = {},
    ) {
        settling?.cancel()
        settling =
            scope.launch {
                animate(fraction, target, velocity, animation) { value, _ ->
                    fraction = value.coerceIn(OPEN, CLOSED)
                }
                done()
            }
    }

    fun enter(
        slide: Boolean,
        prepared: FiniteAnimationSpec<Float>?,
        opened: () -> Unit,
    ) {
        if (!slide) {
            follow(OPEN)
            opened()
            return
        }
        if (prepared != null) follow(PREPARED_TRAVEL)
        settle(OPEN, animation = prepared ?: spec, done = opened)
    }
}

private const val PREPARED_TRAVEL = 0.06f

@Stable
internal class SheetDrag(
    val panel: Modifier = Modifier,
    val grip: Modifier = Modifier,
)

/** The body gets first use of a downward drag. On reversal, lift the sheet before scrolling the body. */
private class SheetPull(
    private val motion: SheetMotion,
    private val release: (Float) -> Unit,
) : NestedScrollConnection {
    private var pulling = false

    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (!pulling || source != NestedScrollSource.UserInput || available.y >= OPEN) return Offset.Zero
        return shift(available.y)
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= OPEN) return Offset.Zero
        return shift(available.y)
    }

    private fun shift(delta: Float): Offset {
        val used = motion.shift(delta)
        pulling = motion.fraction > OPEN
        return Offset(OPEN, used)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!pulling) return Velocity.Zero
        pulling = false
        release(available.y)
        return Velocity(OPEN, available.y)
    }
}
