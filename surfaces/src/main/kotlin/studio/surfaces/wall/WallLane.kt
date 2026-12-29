package studio.surfaces.wall

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.script.model.story.WallFeed
import studio.script.model.story.WallSpec
import studio.script.model.words.P54Words
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Pressable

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
    val tick = rememberTick()
    val words = Studio.lexicon
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val scale = remember(state, maxWidth, density) { state.wall.scale(density, maxWidth) }
        // A lane that is lifted says there how far it has been set.
        val names = state.wall.feeds.map { it.label } + words.setBy(LONGEST_SET)
        val room = with(density) { (maxWidth - (LINE_START + SIDE + GAP).dp).toPx() }
        val beside = remember(look, names, room) { look.besideTime(names, room) }
        Box(
            Modifier.verticalScroll(scroll).padding(top = KNOB.dp).pointerInput(state, scale, tick) {
                detectHorizontalDragGestures { change, moved ->
                    change.consume()
                    if (state.drag(moved * scale.perPixel, scale.reach)) tick()
                }
            },
        ) {
            val line = Modifier.matchParentSize().padding(start = LINE_START.dp, end = SIDE.dp)
            HoleBands(state, line)
            Column {
                for (feed in state.wall.feeds) CameraLane(state, look, motion, feed, LaneRules(beside, scale, tick))
            }
            HoleNames(state, line)
            TheLine(state, motion, line)
        }
    }
}

/** What is the same for every lane of a page. */
@Immutable
private data class LaneRules(
    val beside: Boolean,
    val scale: LaneScale,
    val tick: () -> Unit,
)

@Composable
private fun rememberTick(): () -> Unit {
    val player = LocalHapticPlayer.current
    val spec = Studio.haptics.tick
    return remember(player, spec) { { player?.invoke(spec) } }
}

private fun WallSpec.scale(
    density: Density,
    wide: Dp,
): LaneScale =
    with(density) {
        val line = (wide - (LINE_START + SIDE).dp).toPx().coerceAtLeast(WHOLE)
        val perPixel = span.lengthMs / line.toDouble()
        LaneScale(perPixel, REACH.dp.toPx() * perPixel)
    }

/** With more cameras than fit, the ones behind a way out have to be seen to be chosen. */
@Composable
private fun ShowBehind(
    state: WallState,
    scroll: ScrollState,
) {
    LaunchedEffect(state.walk.now) {
        val feeds = state.wall.feeds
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
    rules: LaneRules,
) {
    val front = state.front.id == feed.id
    val asked = state.walk.now is Way.Out
    val lit = asked && feed in state.walk.behind
    val lifted = state.slide.lifted == feed
    Pressable(
        onClick = { state.touch(feed) },
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = LANE.dp)
                .padding(horizontal = CARD.dp)
                .card(state, feed)
                .slidesBySteps(state.slide, state, feed)
                .semantics { selected = front },
        enabled = lit || !asked,
        description = if (lit) Studio.lexicon.text(P54Words.LOOK_IN, "name" to feed.label) else feed.label,
    ) {
        Column(Modifier.slides(state.slide, feed, rules.scale, rules.tick)) {
            LaneRow(state, look, motion, feed, rules.beside)
            if (lifted && !state.slide.held) {
                SlideButtons(
                    state.slide,
                    feed,
                    Modifier.padding(start = (LINE_START - CARD).dp, end = CARD.dp).onPlaced { motion.buttons = it },
                )
            }
        }
    }
}

@Composable
private fun LaneRow(
    state: WallState,
    look: WallLook,
    motion: WayMotion,
    feed: WallFeed,
    beside: Boolean,
) {
    val bright = state.front.id == feed.id || feed in state.walk.behind
    val tone = if (bright) Studio.colors.onSurfaceHigh else Studio.colors.onSurfaceMedium
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = LANE.dp)
            .marks(state, (LINE_START - CARD).dp, (SIDE - CARD).dp)
            .padding(horizontal = (SIDE - CARD).dp),
        horizontalArrangement = Arrangement.spacedBy(GAP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LanePicture(state, look, feed, Modifier.onPlaced { motion.lanes[feed.id] = it })
        Column(Modifier.weight(WHOLE)) {
            LaneHead(state, look.small, feed, tone, beside)
            LaneEvents(state, feed, Modifier.onPlaced { motion.rails[feed.id] = it })
        }
    }
}

/** Lit behind a way out, pale beside one, lifted off the wall while its clock can be set. */
@Composable
private fun Modifier.card(
    state: WallState,
    feed: WallFeed,
): Modifier {
    val asked = state.walk.now is Way.Out
    val lit = asked && feed in state.walk.behind
    val up = state.slide.lifted == feed
    val pale by animateFloatAsState(if (asked && !lit) PALE else WHOLE, label = "lane")
    val rise by animateFloatAsState(if (up) WHOLE else FLAT, label = "lift")
    // What is lifted lets the band behind it through: a hole goes through every lane.
    val color =
        when {
            up -> Studio.colors.surface2.copy(alpha = SHEER)
            lit -> Studio.colors.surface2
            else -> Color.Transparent
        }
    val edge = if (up) Studio.colors.accent else Color.Transparent
    return graphicsLayer {
        alpha = pale
        // Never larger: its marks have to stay in line with those of the others, and its touches as long as theirs.
        translationY = -rise * RISE.dp.toPx()
    }.background(color, Lifted).border(Studio.dimens.outline, edge, Lifted)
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
private const val FLAT = 0f
private const val RISE = 3
private const val SHEER = 0.55f

/** Ten minutes and more are as wide as a camera can say it. */
private const val LONGEST_SET = 659L
