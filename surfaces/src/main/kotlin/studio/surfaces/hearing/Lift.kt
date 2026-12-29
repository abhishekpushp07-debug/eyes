package studio.surfaces.hearing

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens

/**
 * A paper in his hand. It comes up from the table and follows the finger; one movement upward lays it down, one downward puts it back.
 * A short movement does nothing. Only the layer moves, the paper is never measured again.
 */
@Stable
internal class Lift(
    private val far: Float,
    private val fast: Float,
    still: Boolean,
    private val acts: () -> PaperActs,
) {
    private var finger by mutableFloatStateOf(START)
    private var below by mutableFloatStateOf(if (still) START else END)
    val hand = DraggableState { finger += it }

    /** How far the paper stands from its place, for a paper that is [height] high. */
    fun at(height: Float): Float = finger + below * height

    suspend fun rise() =
        animate(below, START, animationSpec = MotionTokens.timed(RISE_MS)) { value, _ -> below = value }

    suspend fun release(speed: Float) {
        when {
            finger < -far || speed < -fast -> acts().lay()
            finger > far || speed > fast -> acts().putBack()
        }
        animate(finger, START) { value, _ -> finger = value }
    }
}

@Composable
internal fun rememberLift(acts: PaperActs): Lift {
    val now = rememberUpdatedState(acts)
    val density = LocalDensity.current
    val still = Studio.reduceMotion
    val lift = remember(density) { with(density) { Lift(FAR.dp.toPx(), FAST.dp.toPx(), still) { now.value } } }
    LaunchedEffect(lift) { lift.rise() }
    return lift
}

private const val RISE_MS = 220
private const val FAR = 96
private const val FAST = 900
