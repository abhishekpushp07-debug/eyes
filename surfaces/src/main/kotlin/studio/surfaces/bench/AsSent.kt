package studio.surfaces.bench

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.tokens.MotionTokens

/**
 * The recording as it was sent, by one key. It is there while something is not, beside the running time where nothing else
 * stands: so nothing makes room for it, and it lies on no sound.
 */
@Composable
internal fun putBack(desk: BenchDesk) {
    val changed by remember(desk) { derivedStateOf { desk.hands.changed } }
    val comes = MotionTokens.timed<Float>(if (Studio.reduceMotion) FIRST else COMES_MS)
    val light = animateFloatAsState(if (changed) WHOLE else ORIGIN, comes)
    if (!changed) return
    val color = Studio.colors.accent
    Pressable(
        desk::whole,
        Modifier.fillMaxSize().wrapContentSize(Alignment.TopEnd).graphicsLayer { alpha = light.value },
        description = Studio.lexicon.text(P62Words.AS_SENT),
    ) {
        Box(Modifier.size(Studio.dimens.minTouchTarget), Alignment.TopCenter) {
            Spacer(Modifier.size(Studio.dimens.space24, figuresHigh()).drawBehind { goingBack(color) })
        }
    }
}

/** A way that turns round and comes back. */
private fun DrawScope.goingBack(color: Color) {
    val unit = size.width / UNITS
    val pen = unit * PEN
    val round = unit * ROUND
    val tip = Offset(unit * TIP, center.y - round / HALF)
    val bend = Offset(size.width - unit * TIP - round, tip.y)
    drawLine(color, tip, bend, pen, StrokeCap.Round)
    drawArc(color, UP, TURNED, false, bend - Offset(round, ORIGIN), Size(round, round) * HALF, style = Stroke(pen))
    val end = bend + Offset(ORIGIN, round * HALF)
    drawLine(color, end, end - Offset(round, ORIGIN), pen, StrokeCap.Round)
    for (side in listOf(-round, round)) drawLine(color, tip, tip + Offset(round, side), pen, StrokeCap.Round)
}

private const val COMES_MS = 180
private const val UNITS = 24
private const val PEN = 1.8f
private const val ROUND = 4
private const val TIP = 3
private const val UP = -90f
private const val TURNED = 180f
