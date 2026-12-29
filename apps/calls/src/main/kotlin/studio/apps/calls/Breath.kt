package studio.apps.calls

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.say
import studio.ui.kit.tokens.MotionTokens

private const val OUT = 1f
private const val STILL = 0f
private const val OUT_MS = 600
private const val BACK_MS = 1_400
private const val WAITS = 0.4f
private const val WAITS_MS = 2_000
private const val NOBODY_RINGS = 0
private const val DOT = 8
private const val DOT_LINE = 1.5f
private const val CENTRE = 0.5f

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

/** The time that is left, without a number. The frame clock counts it, so a phone without animations tells the truth. */
@Composable
internal fun ringDots(
    fuse: RingFuse,
    word: String = P64Words.RINGS_FOR_A_WHILE,
) {
    val spent = remember(fuse) { mutableFloatStateOf(fuse.spent) }
    val whole = Studio.reduceMotion
    LaunchedEffect(fuse) {
        if (fuse.leftMs == null) return@LaunchedEffect
        val start = withFrameMillis { it }
        while (spent.floatValue < OUT) spent.floatValue = withFrameMillis { fuse.after(it - start) }
    }
    val colour = Studio.colors.onSurfaceMedium
    val step = DOT.dp + Studio.dimens.space12
    Spacer(
        Modifier
            .padding(vertical = Studio.dimens.space12)
            .say(Studio.lexicon.text(word))
            .size(step * RingFuse.DOTS.dec() + DOT.dp, DOT.dp)
            .drawBehind {
                val line = DOT_LINE.dp.toPx()
                repeat(RingFuse.DOTS) { index ->
                    val centre = Offset(step.toPx() * index + size.height * CENTRE, size.height * CENTRE)
                    drawCircle(colour, (size.height - line) * CENTRE, centre, style = Stroke(line))
                    drawCircle(colour, size.height * CENTRE * RingFuse.dot(index, spent.floatValue, whole), centre)
                }
            },
    )
}
