package studio.surfaces.wall

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import studio.script.model.story.LanePart
import studio.script.model.story.WallFeed
import studio.ui.kit.Studio

/**
 * The one line over all lanes. The mark of whoever moves where it stands is drawn once more over it and larger, or the
 * line would hide the very moment it was brought to.
 */
@Composable
internal fun TheLine(
    state: WallState,
    motion: WayMotion,
    modifier: Modifier,
) {
    val ink = Studio.colors.onSurfaceHigh
    val ground = Studio.colors.surface0
    val moving = Studio.colors.accent
    Spacer(
        modifier.onPlaced { motion.line = it }.graphicsLayer().drawBehind {
            val length = state.clock.wall.span.lengthMs
            val place = state.place
            val x = size.width * place / length
            drawLine(ink, Offset(x, EMPTY), Offset(x, size.height), LINE.dp.toPx())
            drawCircle(ink, KNOB.dp.toPx(), Offset(x, EMPTY))
            for (feed in state.clock.wall.feeds) {
                val part = state.lanes[feed].firstOrNull { it.film != null && it.holds(place) } ?: continue
                val rail = motion.line?.boxOf(motion.rails[feed.id]) ?: continue
                translate(top = rail.center.y - center.y) {
                    event(part, length, ground, HELD + LINE)
                    event(part, length, if (feed == state.front) moving else ink, HELD)
                }
            }
        },
    )
}

@Composable
internal fun LaneEvents(
    state: WallState,
    feed: WallFeed,
    modifier: Modifier,
) {
    val rail = Studio.colors.outline
    val moving = if (state.front.id == feed.id) Studio.colors.accent else Studio.colors.onSurfaceLow
    Spacer(
        modifier.fillMaxWidth().height(EVENT_BOX.dp).drawBehind {
            val middle = center.y
            drawLine(rail, Offset(EMPTY, middle), Offset(size.width, middle), THIN.dp.toPx(), StrokeCap.Round)
            for (part in state.lanes[feed]) {
                val color = if (part.film == null) rail else moving
                event(part, state.clock.wall.span.lengthMs, color)
            }
        },
    )
}

/** Somebody moves: a full mark. No picture: a hatched one. A [tall] mark grows to all sides. */
private fun DrawScope.event(
    part: LanePart,
    length: Long,
    color: Color,
    tall: Int = EVENT,
) {
    val high = tall.dp.toPx()
    val more = (high - EVENT.dp.toPx()) / HALF
    val long = (size.width * (part.until - part.from) / length).coerceAtLeast(EVENT.dp.toPx() / HALF)
    val left = (size.width * part.from / length).coerceAtMost(size.width - long) - more
    val wide = long + more * HALF
    val top = center.y - high / HALF
    val corner = CornerRadius(high / QUARTER)
    if (part.film != null) return drawRoundRect(color, Offset(left, top), Size(wide, high), corner)
    drawRoundRect(Color.Black, Offset(left, top), Size(wide, high), corner)
    clipRect(left, top, left + wide, top + high) {
        var x = left - high
        while (x < left + wide) {
            drawLine(color, Offset(x, top + high), Offset(x + high, top), THIN.dp.toPx())
            x += high / HALF
        }
    }
    drawRoundRect(color, Offset(left, top), Size(wide, high), corner, Stroke(THIN.dp.toPx()))
}

internal const val KNOB = 5
private const val EVENT_BOX = 28
private const val EVENT = 16
private const val HELD = 22
private const val LINE = 2
private const val THIN = 1
private const val HALF = 2
private const val QUARTER = 4
private const val EMPTY = 0f
