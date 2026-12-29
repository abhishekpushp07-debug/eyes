package studio.surfaces.grounds

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import studio.script.model.words.P72Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.MotionTokens

/** The last card is empty and says what to do: tap and choose, or go and get it. It is the only one that [lacks] a paper. */
@Composable
internal fun EmptyPlace(
    first: Boolean,
    lacks: Boolean,
    hands: CaseHands,
    modifier: Modifier = Modifier,
) {
    val lex = Studio.lexicon
    val soft = Studio.colors.onSurfaceMedium
    val lay: @Composable (Modifier) -> Unit = { space ->
        Pressable(hands.pick, space.heightIn(min = PAPER.dp)) {
            Text(lex.text(P72Words.LAY), Modifier.fillMaxWidth().padding(Studio.dimens.space16), color = soft)
        }
    }
    val place = modifier.padding(end = STRIP.dp).fillMaxWidth().comesForward(lacks)
    if (!first) {
        Row(place, verticalAlignment = Alignment.CenterVertically) {
            lay(Modifier.weight(FILL))
            Pressable(hands.fetch, description = lex.text(P72Words.FETCH)) { Icon(Icons.Search, null, tint = soft) }
        }
        return
    }
    Column(place) {
        lay(Modifier.fillMaxWidth())
        Pressable(hands.fetch, Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(Studio.dimens.space16),
                Arrangement.spacedBy(Studio.dimens.space12),
                Alignment.CenterVertically,
            ) {
                Icon(Icons.Search, null, tint = soft)
                Text(lex.text(P72Words.FETCH), color = soft)
            }
        }
    }
}

/** Nothing is written on it but what stood there before. It only rises towards him. */
@Composable
private fun Modifier.comesForward(lacks: Boolean): Modifier {
    val rises = animateFloatAsState(if (lacks) CLOSED else OPEN, Studio.moves(SLIDE_MS), label = "place")
    val shape = Studio.shapes.card
    val lit = Studio.colors.surface1
    return graphicsLayer {
        val rise = rises.value
        scaleX = CLOSED + rise * RISE
        scaleY = CLOSED + rise * RISE
        shadowElevation = LIFT.dp.toPx() * rise
        this.shape = shape
    }.then(if (lacks) Modifier.background(lit, shape) else Modifier)
        .dashes(if (lacks) Studio.colors.accent else Studio.colors.outline)
}

/** Without motion everything already lies where it would come to rest. */
@Composable
@ReadOnlyComposable
internal fun Studio.moves(ms: Int): AnimationSpec<Float> = if (reduceMotion) snap() else MotionTokens.timed(ms)

private fun Modifier.dashes(color: Color): Modifier =
    drawWithCache {
        val dash = DASH.dp.toPx()
        val line = Stroke(STROKE.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
        val corner = CornerRadius(CORNER.dp.toPx())
        onDrawBehind { drawRoundRect(color, cornerRadius = corner, style = line) }
    }

private const val FILL = 1f
private const val LIFT = 6
private const val RISE = 0.03f
private const val DASH = 6
private const val STROKE = 1.5f
private const val CORNER = 16
