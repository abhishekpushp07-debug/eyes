package studio.ui.phone.envelope

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import kotlin.math.PI
import kotlin.math.cos

/**
 * An envelope with one sentence of his. At [Seal.OPEN] the sentence lies unfolded over it, at [Seal.CLOSED] it is inside, the
 * flap is down and the [day] is stamped on it. Without [words] there is only the envelope. Nothing but [progress] moves, and it
 * is read while drawing. It says nothing to a screen reader: the screen around it does.
 */
@Composable
public fun Envelope(
    day: String?,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    words: String? = null,
) {
    val ink = Studio.colors.onPaper
    val front = Studio.colors.paper
    val back = ink.copy(alpha = SHADE).compositeOver(front)
    val line = ink.copy(alpha = LINE)
    val size = Modifier.size(WIDE.dp, HIGH.dp)
    // An open flap stands above the envelope. A closed one needs no room.
    val room = if (words == null) HIGH else HIGH + RISES
    Box(modifier.clearAndSetSemantics {}.heightIn(min = room.dp).clipToBounds(), Alignment.BottomCenter) {
        Box(
            size.drawWithCache {
                val flap = flap()
                onDrawBehind {
                    drawRect(back)
                    val turned = Seal.flap(progress())
                    if (turned < HALF) flap(flap, turned, back, line)
                }
            },
        )
        if (words != null) Sheet(words, progress)
        Box(
            size.drawWithCache {
                val flap = flap()
                val pocket = pocket()
                onDrawBehind {
                    drawPath(pocket, front)
                    drawPath(pocket, line, style = Stroke(THIN.dp.toPx()))
                    val turned = Seal.flap(progress())
                    if (turned >= HALF) flap(flap, turned, front, line)
                }
            },
        ) { if (day != null) Stamp(day, progress) }
    }
}

/** The pocket is cut out at the top, so the sheet is seen until the flap comes down. */
private fun CacheDrawScope.pocket(): Path =
    Path().apply {
        lineTo(size.width * HALF, size.height * CUT)
        lineTo(size.width, NONE)
        lineTo(size.width, size.height)
        lineTo(NONE, size.height)
        close()
    }

private fun CacheDrawScope.flap(): Path =
    Path().apply {
        lineTo(size.width * HALF, RISES.dp.toPx())
        lineTo(size.width, NONE)
        close()
    }

/** It turns over the upper edge: open it stands above the envelope, closed it lies on it. */
private fun DrawScope.flap(
    path: Path,
    turned: Float,
    paint: Color,
    line: Color,
) = scale(SEEN, -cos(PI * turned).toFloat(), Offset.Zero) {
    drawPath(path, paint)
    drawPath(path, line, style = Stroke(THIN.dp.toPx()))
}

/** Its words stand above the pocket, and its foot in it. The upper half turns down over the lower one, then it slides in. */
@Composable
private fun Sheet(
    words: String,
    progress: () -> Float,
) {
    val ink = Studio.colors.onPaper
    val paper = Studio.colors.paper
    val back = ink.copy(alpha = SHADE * HALF).compositeOver(paper)
    val line = ink.copy(alpha = LINE)
    Text(
        words,
        Modifier
            .padding(bottom = (HIGH - FOOT).dp)
            .width(SHEET.dp)
            .graphicsLayer {
                val gone = Seal.slide(progress())
                translationY = gone * (size.height * HALF - (FOOT - SINKS).dp.toPx())
                alpha = if (gone < Seal.CLOSED) SEEN else NONE
            }.drawBehind {
                val half = size.height * HALF
                val turn = cos(PI * Seal.fold(progress())).toFloat()
                val top = if (turn > NONE) half * (SEEN - turn) else half
                val seen = Size(size.width, size.height - top)
                if (turn > -SEEN) drawRect(paper, Offset(NONE, top), seen)
                if (turn < NONE) drawRect(back, Offset(NONE, half), Size(size.width, half * -turn))
                drawRect(line, Offset(NONE, top), seen, style = Stroke(THIN.dp.toPx()))
            }.padding(Studio.dimens.space16)
            .padding(bottom = (FOOT - INNER).dp)
            .graphicsLayer { alpha = (SEEN - Seal.fold(progress()) * FADES).coerceAtLeast(NONE) },
        style = Studio.type.header.copy(textAlign = TextAlign.Center),
        color = ink,
    )
}

@Composable
private fun BoxScope.Stamp(
    day: String,
    progress: () -> Float,
) {
    val ink = Studio.colors.onPaper.copy(alpha = STAMP)
    Text(
        day,
        Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = Studio.dimens.space12)
            .graphicsLayer {
                val down = Seal.stamp(progress())
                alpha = down
                rotationZ = TILT
                scaleX = LIFTED + (SEEN - LIFTED) * down
                scaleY = scaleX
            }.border(Studio.dimens.space2, ink, RectangleShape)
            .padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space4),
        style = Studio.type.label,
        color = ink,
    )
}

private const val WIDE = 264
private const val HIGH = 132
private const val SHEET = 240
private const val FOOT = 48
private const val INNER = 8
private const val SINKS = 24
private const val CUT = 0.5f
private const val RISES = 76
private const val HALF = 0.5f
private const val NONE = 0f
private const val SEEN = 1f
private const val SHADE = 0.12f
private const val LINE = 0.25f
private const val THIN = 1
private const val FADES = 3f
private const val STAMP = 0.75f
private const val TILT = -6f
private const val LIFTED = 1.4f
