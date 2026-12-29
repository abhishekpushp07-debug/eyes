package studio.surfaces.wall

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.script.model.story.WallFeed
import studio.script.model.words.P54Words
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

/** All cameras on one line of time, from the first to the last minute. A finger anywhere on them moves the line. */
@Composable
internal fun CameraLanes(
    state: WallState,
    look: WallLook,
    motion: WayMotion,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    ShowBehind(state, scroll)
    val player = LocalHapticPlayer.current
    val tick = Studio.haptics.tick
    val names =
        state.clock.wall.feeds
            .map { it.label }
    BoxWithConstraints(modifier) {
        val room = with(LocalDensity.current) { (maxWidth - (LINE_START + SIDE + GAP).dp).toPx() }
        val beside = remember(look, names, room) { look.besideTime(names, room) }
        Box(
            Modifier.verticalScroll(scroll).padding(top = KNOB.dp).pointerInput(state, player) {
                val line = size.width - (LINE_START + SIDE).dp.toPx()
                val perPixel = state.clock.wall.span.lengthMs / line.coerceAtLeast(WHOLE).toDouble()
                detectHorizontalDragGestures { change, moved ->
                    change.consume()
                    if (state.drag(moved * perPixel, REACH.dp.toPx() * perPixel)) player?.invoke(tick)
                }
            },
        ) {
            Column {
                for (feed in state.clock.wall.feeds) CameraLane(state, look, motion, feed, beside)
            }
            TheLine(state, motion, Modifier.matchParentSize().padding(start = LINE_START.dp, end = SIDE.dp))
        }
    }
}

/** With more cameras than fit, the ones behind a way out have to be seen to be chosen. */
@Composable
private fun ShowBehind(
    state: WallState,
    scroll: ScrollState,
) {
    LaunchedEffect(state.walk.now) {
        val feeds = state.clock.wall.feeds
        val rows = state.walk.behind.map(feeds::indexOf)
        if (rows.isEmpty()) return@LaunchedEffect
        val high = (scroll.maxValue + scroll.viewportSize) / feeds.size
        val lowest = (rows.max() + SINGLE) * high - scroll.viewportSize
        scroll.animateScrollTo(scroll.value.coerceIn(lowest, maxOf(lowest, rows.min() * high)))
    }
}

@Composable
private fun CameraLane(
    state: WallState,
    look: WallLook,
    motion: WayMotion,
    feed: WallFeed,
    beside: Boolean,
) {
    val front = state.front.id == feed.id
    val asked = state.walk.now is Way.Out
    val lit = asked && feed in state.walk.behind
    val pale by animateFloatAsState(if (asked && !lit) PALE else WHOLE, label = "lane")
    Pressable(
        onClick = { state.walk.choose(feed) },
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = LANE.dp)
                .padding(horizontal = CARD.dp)
                .graphicsLayer { alpha = pale }
                .background(if (lit) Studio.colors.surface2 else Color.Transparent, Lifted)
                .semantics { selected = front },
        enabled = lit || !asked,
        description = if (lit) Studio.lexicon.text(P54Words.LOOK_IN, "name" to feed.label) else feed.label,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = (SIDE - CARD).dp),
            horizontalArrangement = Arrangement.spacedBy(GAP.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LanePicture(state, look, feed, Modifier.onPlaced { motion.lanes[feed.id] = it })
            Column(Modifier.weight(WHOLE)) {
                val tone = if (front || lit) Studio.colors.onSurfaceHigh else Studio.colors.onSurfaceMedium
                LaneHead(state, look.small, feed, tone, beside)
                LaneEvents(state, feed, Modifier.onPlaced { motion.rails[feed.id] = it })
            }
        }
    }
}

/** Name and time. Where one name leaves no room for it, the time of every lane stands under the name. */
@Composable
private fun ColumnScope.LaneHead(
    state: WallState,
    face: ClockFace,
    feed: WallFeed,
    color: Color,
    beside: Boolean,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(GAP.dp)) {
        Text(
            feed.label,
            Modifier.weight(WHOLE),
            Studio.type.meta,
            color,
            maxLines = SINGLE,
            overflow = TextOverflow.Ellipsis,
        )
        if (beside) LaneTime(state, face, feed, color)
    }
    if (!beside) LaneTime(state, face, feed, color, Modifier.align(Alignment.End))
}

/** The time this camera prints, under those of the others and for each of them, so that only comparing tells. */
@Composable
private fun LaneTime(
    state: WallState,
    face: ClockFace,
    feed: WallFeed,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val size = with(LocalDensity.current) { face.size.toDpSize() }
    Spacer(
        modifier.size(size).graphicsLayer().drawBehind {
            with(face) { print(state.clock.secondOfDay(feed, state.place), color) }
        },
    )
}

@Composable
private fun LanePicture(
    state: WallState,
    look: WallLook,
    feed: WallFeed,
    modifier: Modifier,
) {
    val edge = if (state.front.id == feed.id) Studio.colors.accent else Color.Transparent
    Spacer(
        modifier
            .size(WIDTH.dp, HEIGHT.dp)
            .graphicsLayer {
                shape = Round
                clip = true
            }.drawBehind {
                camera(look, state.clock, feed, state.place, size.toRect())
                val corner = CornerRadius(ROUND.dp.toPx())
                drawRoundRect(edge, size = size, cornerRadius = corner, style = Stroke(EDGE.dp.toPx()))
            },
    )
}

private const val ROUND = 6
private const val CARD = 6
private val Round = RoundedCornerShape(ROUND.dp)
private val Lifted = RoundedCornerShape((ROUND + CARD).dp)
private const val LANE = 60
private const val WIDTH = 80
private const val HEIGHT = 45
private const val SIDE = 12
private const val GAP = 10
private const val LINE_START = SIDE + WIDTH + GAP
private const val EDGE = 2
private const val REACH = 7
private const val SINGLE = 1
private const val PALE = 0.35f
private const val WHOLE = 1f
