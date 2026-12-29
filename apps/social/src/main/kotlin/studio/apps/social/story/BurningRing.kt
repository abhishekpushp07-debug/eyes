package studio.apps.social.story

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.tokens.Dimens
import studio.ui.kit.tokens.MotionTokens

private const val WHOLE = 1f
private const val OUT = 0f
private const val HALF = 2f
private const val RUN_MS = 400
private const val AT_ONCE = 0

/** [line] is what is left, [track] is where it has been. */
@Immutable
internal data class RingInk(
    val line: Color,
    val track: Color,
    val width: Dp,
)

/** Kept is closed for good, seen is thinner until its last hour. The frame of an ended one is drawn darker: it is all that is left. */
@Composable
internal fun ringInk(life: StoryLife): RingInk {
    val colors = Studio.colors
    val line = if (life.kept) colors.pin else colors.accent
    val track = if (life.up || life.kept) colors.outline else colors.onSurfaceLow
    return RingInk(line, track, if (life.seen && !life.kept && !life.last) Dimens.space2 else Dimens.space4)
}

/** Runs from one state into the next: out when its time is up, closed when it is kept. */
@Composable
internal fun ringPart(life: StoryLife): State<Float> {
    val pace = if (Studio.reduceMotion) AT_ONCE else RUN_MS
    return animateFloatAsState(life.part, MotionTokens.timed(pace), label = "ring")
}

/** A fuse: it starts in the middle above and burns with the clock. [part] is read while drawing only. */
internal fun Modifier.burningRing(
    ink: RingInk,
    corner: Dp,
    part: () -> Float,
): Modifier =
    drawWithCache {
        val inset = Dimens.space4.toPx() / HALF
        val outline = fuse(size, inset, corner.toPx())
        val measure = PathMeasure().apply { setPath(outline, forceClosed = false) }
        val rest = Path()
        val track = Stroke(Dimens.outline.toPx())
        val line = Stroke(ink.width.toPx(), cap = StrokeCap.Round)
        onDrawBehind {
            val left = part().coerceIn(OUT, WHOLE)
            drawPath(outline, ink.track, style = track)
            if (left > OUT) {
                rest.rewind()
                measure.getSegment(measure.length * (WHOLE - left), measure.length, rest)
                drawPath(rest, ink.line, style = line)
            }
        }
    }

/** Clockwise from the middle of the upper edge, once around. */
private fun fuse(
    size: Size,
    inset: Float,
    corner: Float,
): Path {
    val right = size.width - inset
    val bottom = size.height - inset
    val middle = size.width / HALF
    return Path().apply {
        moveTo(middle, inset)
        lineTo(right - corner, inset)
        quadraticTo(right, inset, right, inset + corner)
        lineTo(right, bottom - corner)
        quadraticTo(right, bottom, right - corner, bottom)
        lineTo(inset + corner, bottom)
        quadraticTo(inset, bottom, inset, bottom - corner)
        lineTo(inset, inset + corner)
        quadraticTo(inset, inset, inset + corner, inset)
        lineTo(middle, inset)
    }
}
