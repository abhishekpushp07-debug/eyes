package studio.surfaces.bench

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import studio.engine.bench.Bench
import studio.kernel.Lexicon
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundSide
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens

/** Only a voice that was recorded on two channels has sides to turn to. */
internal val SoundBench.turns: Boolean
    get() = layers.any { it.kind == LayerKind.VOICE && it.left != it.right }

internal fun SoundBench.carries(form: Bench.Form): Boolean = form != Bench.Form.SIDE || turns

/**
 * A head seen from above. A finger anywhere on the bar turns it, and the voice of that side comes near while the other goes
 * away: in the ear, in the picture and in the words. The [key] stands on the side to which the head looks. While it looks ahead
 * there is none, and whoever has never turned a head reads there that he can. Left is left in every language.
 */
@Composable
internal fun turnBar(
    hands: () -> Hands,
    set: (Hands) -> Unit,
    coach: PullCoach = PullCoach.Over,
    key: @Composable (side: SoundSide, here: Boolean) -> Unit = { _, _ -> },
) {
    val now by rememberUpdatedState(hands)
    val turned = { next: Hands ->
        if (next.turn != FIRST) coach.known()
        set(next)
    }
    val turn = rememberTurning({ now() }, turned)
    val looks by remember { derivedStateOf { now().looks } }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = HEAD.dp)
                .pointerInput(turn) { detectTapGestures { turn.tapped(it.x / size.width) } }
                .pointerInput(
                    turn,
                ) { pulled({ (now().turn + Hands.FULL) / HALF }) { turn.to(it * HALF - Hands.FULL) } },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (side in listOf(SoundSide.LEFT, SoundSide.MIDDLE, SoundSide.RIGHT)) {
                if (side == SoundSide.MIDDLE) {
                    head({ now() }, turn)
                } else {
                    Box(Modifier.weight(WHOLE), Alignment.CenterEnd) {
                        Box(Modifier.onlyIf(looks == side)) { key(side, looks == side) }
                        if (side == SoundSide.LEFT) saysItTurns(coach.due) { now() }
                    }
                }
            }
        }
    }
}

/**
 * In the empty place of a key, right beside the head: a press on the words turns it too, for the whole bar does. They take their
 * height as long as this page is open, so nothing moves when they go. The reader hears the same from the head itself.
 */
@Composable
private fun saysItTurns(
    due: Boolean,
    hands: () -> Hands,
) {
    if (!remember { due }) return
    Text(
        Studio.lexicon.text(P62Words.TURN),
        Modifier
            .clearAndSetSemantics {}
            .graphicsLayer { alpha = if (due && hands().turn == FIRST) WHOLE else ORIGIN }
            .padding(end = Studio.dimens.space8),
        Studio.type.label.copy(textAlign = TextAlign.End),
        Studio.colors.onSurfaceMedium,
    )
}

/** A key that is not there still takes its height, so that nothing above it moves when it comes. */
private fun Modifier.onlyIf(here: Boolean): Modifier =
    if (here) {
        semantics { traversalIndex = WHOLE }
    } else {
        clearAndSetSemantics {}.layout { key, room ->
            val size = key.measure(room)
            layout(size.width, size.height) {}
        }
    }

/** Every way to turn the head ends here. A press turns it all the way, and the voices wander with it. */
private class Turning(
    private val hands: () -> Hands,
    private val set: (Hands) -> Unit,
    private val glide: ((from: Float, to: Float, step: (Float) -> Unit) -> Job)?,
) {
    private var going: Job? = null

    fun to(turn: Float) {
        going?.cancel()
        set(hands().turned(turn))
    }

    /** Beside the head it turns to that side, on the head it looks ahead again. */
    fun tapped(at: Float) {
        val aim =
            if (at < EDGE) {
                -Hands.FULL
            } else if (at > WHOLE - EDGE) {
                Hands.FULL
            } else {
                Hands.NONE
            }
        val glide = glide ?: return to(aim)
        going?.cancel()
        going = glide(hands().turn.toFloat(), aim) { set(hands().turned(it)) }
    }

    private companion object {
        const val EDGE = 0.38f
    }
}

@Composable
private fun rememberTurning(
    hands: () -> Hands,
    set: (Hands) -> Unit,
): Turning {
    val latest by rememberUpdatedState(set)
    val feel by rememberUpdatedState(LocalHapticPlayer.current)
    val tick = Studio.haptics.tick
    val scope = rememberCoroutineScope()
    val still = Studio.reduceMotion
    return remember(tick, scope, still) {
        val felt = { next: Hands ->
            val before = hands().looks
            latest(next)
            if (next.looks != before && next.looks != SoundSide.MIDDLE) feel?.invoke(tick)
        }
        val glide = { from: Float, to: Float, step: (Float) -> Unit ->
            scope.launch { animate(from, to, animationSpec = MotionTokens.timed(TURN_MS)) { at, _ -> step(at) } }
        }
        Turning(hands, felt, glide.takeUnless { still })
    }
}

@Composable
private fun head(
    hands: () -> Hands,
    turn: Turning,
) {
    val words = Studio.lexicon
    val at by remember { derivedStateOf { hands().turn } }
    val colors = Studio.colors
    val voice = layerLight(LayerKind.VOICE)
    Spacer(
        Modifier
            .size(HEAD.dp)
            .semantics {
                contentDescription = words.text(P62Words.TURN)
                stateDescription = words.turned(at)
                progressBarRangeInfo = ProgressBarRangeInfo(at.toFloat(), -Hands.FULL..Hands.FULL, BETWEEN)
                setProgress { to ->
                    if (to.isFinite()) turn.to(hands().stepTo(to))
                    to.isFinite()
                }
            }.drawBehind {
                val now = hands()
                voices(now, voice)
                rotate(now.turn / Hands.FULL * WIDEST) { skull(colors.surface3, colors.onSurfaceMedium, colors.accent) }
            },
    )
}

private fun Lexicon.turned(turn: Int): String {
    val half = Hands(turn = turn).stepTo(turn.toFloat()).toInt()
    if (half == FIRST) return text(P62Words.AHEAD)
    val side = text(P62Words.of(if (half < FIRST) SoundSide.LEFT else SoundSide.RIGHT))
    return if (half in -Hands.HALFWAY..Hands.HALFWAY) text(P62Words.HALFWAY, "side" to side) else side
}

/** The two voices stay where they are, only the head turns. What it turns away from grows faint. */
private fun DrawScope.voices(
    hands: Hands,
    color: Color,
) {
    val pen = Stroke(size.width * PEN)
    for ((side, middle) in Sides) {
        val alpha = FAINT + (WHOLE - FAINT) * hands.share(side)
        for (ring in Rings) {
            val round = size.width * ring
            val corner = Offset(center.x - round, center.y - round)
            drawArc(color, middle - OPEN, OPEN * HALF, false, corner, Size(round * HALF, round * HALF), alpha, pen)
        }
    }
}

private fun DrawScope.skull(
    fill: Color,
    edge: Color,
    front: Color,
) {
    val round = size.width * SKULL
    val pen = Stroke(size.width * PEN)
    drawCircle(front, round * NOSE, Offset(center.x, center.y - round))
    val ear = Size(round * NOSE, round * EAR)
    for (x in listOf(center.x - round, center.x + round)) {
        drawOval(edge, Offset(x - ear.width / HALF, center.y - ear.height / HALF), ear)
    }
    drawCircle(fill, round)
    drawCircle(edge, round, style = pen)
}

private val Sides = listOf(listOf(SoundSide.LEFT) to BACKWARD, listOf(SoundSide.RIGHT) to FORWARD)
private val Rings = listOf(NEAR_RING, FAR_RING)
private const val FORWARD = 0f
private const val BACKWARD = 180f
private const val NEAR_RING = 0.34f
private const val FAR_RING = 0.42f
private const val HEAD = 72
private const val BETWEEN = 3
private const val TURN_MS = 180
private const val WIDEST = 62f
private const val OPEN = 32f
private const val PEN = 0.03f
private const val SKULL = 0.21f
private const val NOSE = 0.36f
private const val EAR = 0.7f
private const val FAINT = 0.12f
