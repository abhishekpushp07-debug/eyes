package studio.apps.calls

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens

private const val OUT = 1f
private const val STILL = 0f
private const val OUT_MS = 600
private const val BACK_MS = 1_400
private const val WAITS = 0.4f
private const val WAITS_MS = 2_000
private const val NOBODY_RINGS = 0

/**
 * One breath in each of the [rounds] that the sound of the ring counts, so what he sees, hears and feels is one thing. The
 * value is for the draw phase: ten seconds of ringing compose nothing.
 */
@Composable
internal fun rememberBreath(
    rounds: IntState,
    alive: Boolean,
): () -> Float {
    val breath = remember { Animatable(STILL) }
    val moves = alive && !Studio.reduceMotion
    LaunchedEffect(rounds, moves) {
        if (!moves) {
            breath.animateTo(STILL, MotionTokens.timed(OUT_MS))
            return@LaunchedEffect
        }
        snapshotFlow { rounds.intValue }.filter { it > NOBODY_RINGS }.collectLatest {
            breath.animateTo(OUT, MotionTokens.timed(OUT_MS))
            breath.animateTo(STILL, MotionTokens.timed(BACK_MS))
        }
    }
    return remember(breath) { { breath.value } }
}

/** She waits and it is his turn: four seconds for a breath, and hardly to be seen. */
@Composable
internal fun rememberWaiting(alive: Boolean): () -> Float {
    val breath = remember { Animatable(STILL) }
    val moves = alive && !Studio.reduceMotion
    LaunchedEffect(moves) {
        while (moves) {
            breath.animateTo(WAITS, MotionTokens.timed(WAITS_MS))
            breath.animateTo(STILL, MotionTokens.timed(WAITS_MS))
        }
        breath.animateTo(STILL, MotionTokens.timed(OUT_MS))
    }
    return remember(breath) { { breath.value } }
}
