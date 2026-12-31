package studio.ui.settings.panel

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * The one sign of the panel. Open it waits, closed with a point in it something is held: a moment, a yes, a seal. The
 * difference is a shape and not a colour. [closed] runs from zero to one.
 */
internal fun DrawScope.ring(
    closed: Float,
    ink: Color,
    middle: Offset = center,
) {
    val radius = RADIUS.dp.toPx()
    drawArc(
        ink,
        startAngle = GAP_END,
        sweepAngle = OPEN_SWEEP + (CIRCLE - OPEN_SWEEP) * closed,
        useCenter = false,
        topLeft = middle - Offset(radius, radius),
        size = Size(radius * HALVES, radius * HALVES),
        style = Stroke(STROKE.dp.toPx(), cap = StrokeCap.Round),
    )
    drawCircle(ink, POINT.dp.toPx() * closed, middle)
}

/** Not ticked and not reached yet. A ring with a gap would look like something that is still loading. */
internal fun DrawScope.empty(ink: Color) = drawCircle(ink, RADIUS.dp.toPx(), style = Stroke(STROKE.dp.toPx()))

internal const val OPEN = 0f
internal const val CLOSED = 1f

/** Lines longer than this are hard to read, on a tablet too. */
internal const val WIDEST = 456
private const val HALVES = 2f
private const val RADIUS = 6
private const val STROKE = 1.75f
private const val POINT = 2.25f
private const val CIRCLE = 360f

/** The ring is open for seventy degrees at the upper right, where a hand would set the pen down. */
private const val OPEN_SWEEP = 290f
private const val GAP_END = -10f
