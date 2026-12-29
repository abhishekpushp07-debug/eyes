package studio.surfaces.wall

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.script.model.story.LanePart
import studio.script.model.story.WallFeed
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

/** All cameras on one line of time, from the first to the last minute. A finger anywhere on them moves the line. */
@Composable
internal fun CameraLanes(
    state: WallState,
    look: WallLook,
    modifier: Modifier = Modifier,
) {
    val player = LocalHapticPlayer.current
    val tick = Studio.haptics.tick
    val ink = Studio.colors.onSurfaceHigh
    Box(
        modifier.padding(top = KNOB.dp).pointerInput(state, player) {
            val line = size.width - (LINE_START + SIDE).dp.toPx()
            val perPixel = state.clock.wall.span.lengthMs / line.coerceAtLeast(WHOLE).toDouble()
            detectHorizontalDragGestures { change, moved ->
                change.consume()
                if (state.drag(moved * perPixel, REACH.dp.toPx() * perPixel)) player?.invoke(tick)
            }
        },
    ) {
        Column {
            for (feed in state.clock.wall.feeds) CameraLane(state, look, feed)
        }
        Spacer(
            Modifier
                .matchParentSize()
                .padding(start = LINE_START.dp, end = SIDE.dp)
                .graphicsLayer()
                .drawBehind {
                    val x =
                        size.width * state.place /
                            state.clock.places.last
                                .coerceAtLeast(SINGLE.toLong())
                    drawLine(ink, Offset(x, EMPTY), Offset(x, size.height), LINE.dp.toPx())
                    drawCircle(ink, KNOB.dp.toPx(), Offset(x, EMPTY))
                },
        )
    }
}

@Composable
private fun CameraLane(
    state: WallState,
    look: WallLook,
    feed: WallFeed,
) {
    val front = state.front.id == feed.id
    Pressable(
        onClick = { state.bring(feed) },
        modifier = Modifier.fillMaxWidth().heightIn(min = LANE.dp).semantics { selected = front },
        description = feed.label,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = SIDE.dp),
            horizontalArrangement = Arrangement.spacedBy(GAP.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LanePicture(state, look, feed)
            Column(Modifier.weight(WHOLE)) {
                val tone = if (front) Studio.colors.onSurfaceHigh else Studio.colors.onSurfaceMedium
                Text(
                    feed.label,
                    style = Studio.type.meta,
                    color = tone,
                    maxLines = SINGLE,
                    overflow = TextOverflow.Ellipsis,
                )
                LaneEvents(state, feed)
            }
        }
    }
}

@Composable
private fun LanePicture(
    state: WallState,
    look: WallLook,
    feed: WallFeed,
) {
    val edge = if (state.front.id == feed.id) Studio.colors.accent else Color.Transparent
    Spacer(
        Modifier
            .size(WIDTH.dp, HEIGHT.dp)
            .graphicsLayer {
                shape = Round
                clip = true
            }.drawBehind {
                val place = state.place
                camera(look, state.clock, feed, place, size.toRect())
                with(look.small) { print(state.clock, feed, place, inset = STAMP.dp.toPx()) }
                val corner = CornerRadius(ROUND.dp.toPx())
                drawRoundRect(edge, size = size, cornerRadius = corner, style = Stroke(EDGE.dp.toPx()))
            },
    )
}

@Composable
private fun LaneEvents(
    state: WallState,
    feed: WallFeed,
) {
    val rail = Studio.colors.outline
    val moving = if (state.front.id == feed.id) Studio.colors.accent else Studio.colors.onSurfaceLow
    Spacer(
        Modifier.fillMaxWidth().height(EVENT_BOX.dp).drawBehind {
            val middle = center.y
            drawLine(rail, Offset(EMPTY, middle), Offset(size.width, middle), EDGE.dp.toPx() / HALF, StrokeCap.Round)
            for (part in state.lanes[feed]) {
                event(
                    part,
                    state.clock.wall.span.lengthMs,
                    if (part.film ==
                        null
                    ) {
                        rail
                    } else {
                        moving
                    },
                )
            }
        },
    )
}

/** Somebody moves: a full mark. No picture: a hatched one. */
private fun DrawScope.event(
    part: LanePart,
    length: Long,
    color: Color,
) {
    val high = EVENT.dp.toPx()
    val from = size.width * part.from / length
    val wide = (size.width * (part.until - part.from) / length).coerceAtLeast(high / HALF)
    val left = from.coerceAtMost(size.width - wide)
    val top = center.y - high / HALF
    val corner = CornerRadius(high / QUARTER)
    if (part.film != null) return drawRoundRect(color, Offset(left, top), Size(wide, high), corner)
    drawRoundRect(Color.Black, Offset(left, top), Size(wide, high), corner)
    clipRect(left, top, left + wide, top + high) {
        var x = left - high
        while (x < left + wide) {
            drawLine(color, Offset(x, top + high), Offset(x + high, top), EDGE.dp.toPx() / HALF)
            x += high / HALF
        }
    }
    drawRoundRect(color, Offset(left, top), Size(wide, high), corner, Stroke(EDGE.dp.toPx() / HALF))
}

private val Round = RoundedCornerShape(ROUND.dp)
private const val LANE = 60
private const val WIDTH = 80
private const val HEIGHT = 45
private const val SIDE = 12
private const val GAP = 10
private const val LINE_START = SIDE + WIDTH + GAP
private const val EVENT_BOX = 28
private const val EVENT = 16
private const val ROUND = 6
private const val EDGE = 2
private const val LINE = 2
private const val KNOB = 5
private const val STAMP = 3
private const val REACH = 7
private const val HALF = 2
private const val QUARTER = 4
private const val SINGLE = 1
private const val WHOLE = 1f
private const val EMPTY = 0f
