package studio.surfaces.wall

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.requiredWidthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.dp
import studio.script.model.story.FeedExit
import studio.script.model.words.P54Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.MotionTokens

/**
 * The step from one picture into the next. The one he leaves goes back a little, the one the player names comes out of
 * its lane and grows into its place, while the clock runs on in both. Everything here is read while drawing.
 */
@Stable
internal class WayMotion {
    /** How far the picture in front has gone back. */
    val back = Animatable(REST)

    /** How far the next one has come. */
    val come = Animatable(REST)

    var page: LayoutCoordinates? = null
    var front: LayoutCoordinates? = null
    var line: LayoutCoordinates? = null
    var buttons: LayoutCoordinates? = null
    val lanes = mutableMapOf<String, LayoutCoordinates>()
    val rails = mutableMapOf<String, LayoutCoordinates>()

    /** Where a part of the page lies on it, or null before it has been laid out. */
    fun box(part: LayoutCoordinates?): Rect? = page?.boxOf(part)

    fun GraphicsLayerScope.stepBack(reduced: Boolean) {
        alpha = ALL - back.value * PALE
        if (reduced) return
        scaleX = ALL - back.value * SMALLER
        scaleY = scaleX
        shape = RoundedCornerShape((back.value * ROUND).dp)
        clip = true
    }
}

internal fun LayoutCoordinates.boxOf(part: LayoutCoordinates?): Rect? {
    if (part == null || !part.isAttached || !isAttached) return null
    return localBoundingBoxOf(part, clipBounds = false)
}

@Composable
internal fun MoveAlong(
    state: WallState,
    motion: WayMotion,
) {
    val step = if (Studio.reduceMotion) SHORT_MS else BACK_MS
    val coming = if (Studio.reduceMotion) SHORT_MS else COME_MS
    LaunchedEffect(state.walk.now) {
        when (state.walk.now) {
            is Way.Out -> {
                motion.back.animateTo(ALL, MotionTokens.timed(step))
            }

            is Way.Into -> {
                motion.come.snapTo(REST)
                motion.come.animateTo(ALL, MotionTokens.timed(coming, Arriving))
                motion.back.snapTo(REST)
                state.walk.arrive()
            }

            Way.None -> {
                motion.back.animateTo(REST, MotionTokens.timed(step))
            }
        }
    }
}

/** The picture on its way from its lane to the front. It lies over the page, so it moves nothing else. */
@Composable
internal fun ComingCamera(
    state: WallState,
    look: WallLook,
    motion: WayMotion,
) {
    if (state.walk.now !is Way.Into) return
    val reduced = Studio.reduceMotion
    Spacer(
        Modifier
            .fillMaxSize()
            .graphicsLayer { if (reduced) alpha = motion.come.value }
            .drawBehind {
                val to = motion.box(motion.front) ?: return@drawBehind
                val from = motion.box(motion.lanes[state.front.id]).takeUnless { reduced } ?: to
                val at = lerp(from, to, motion.come.value)
                val corner = CornerRadius((ALL - motion.come.value) * ROUND.dp.toPx())
                clipPath(Path().apply { addRoundRect(RoundRect(at, corner)) }) {
                    camera(look, state.clock, state.front, state.place, at)
                }
            },
    )
}

/** A thin mark for every way out, always there, whether anybody goes or not. It lies at the edge nearest to the way. */
@Composable
internal fun BoxScope.WaysOut(state: WallState) {
    val open = (state.walk.now as? Way.Out)?.exit
    for (exit in state.front.exits) {
        val edge = exit.box()?.let(::edge) ?: continue
        Pressable(
            onClick = { state.walk.leave(exit) },
            modifier = Modifier.align(edge.align).then(edge.size()),
            description = Studio.lexicon.text(P54Words.WAY_OUT, "name" to exit.label),
        ) {
            Spacer(Modifier.fillMaxSize().drawBehind { mark(edge, open = exit == open) })
        }
    }
}

private fun DrawScope.mark(
    edge: Edge,
    open: Boolean,
) {
    val thick = (if (open) OPEN else THIN).dp.toPx()
    val away = AWAY.dp.toPx()
    val across = if (edge.upright) size.width else size.height
    val along = (if (edge.upright) size.height else size.width) - away * TWO
    val start = if (edge.far) across - thick - away else away
    val corner = if (edge.upright) Offset(start, away) else Offset(away, start)
    val bar = if (edge.upright) Size(thick, along) else Size(along, thick)
    val rim = Size(bar.width + HAIR * TWO, bar.height + HAIR * TWO)
    drawRoundRect(Color.Black, corner - Offset(HAIR, HAIR), rim, CornerRadius(thick), alpha = SHADE)
    drawRoundRect(if (open) ColorTokens.Dark.accent else Color.White, corner, bar, CornerRadius(thick))
}

/** Where the mark of a way lies: [upright] at the left or right edge, [far] at the right or the lower one. */
private class Edge(
    val upright: Boolean,
    val far: Boolean,
    private val length: Float,
    private val start: Float,
) {
    val align: BiasAlignment
        get() {
            val along = if (length < ALL) start / (ALL - length) * TWO - ALL else REST
            val across = if (far) ALL else -ALL
            return if (upright) BiasAlignment(across, along) else BiasAlignment(along, across)
        }

    fun size(): Modifier =
        if (upright) {
            Modifier.width(TARGET.dp).fillMaxHeight(length).requiredHeightIn(min = TARGET.dp)
        } else {
            Modifier.height(TARGET.dp).fillMaxWidth(length).requiredWidthIn(min = TARGET.dp)
        }
}

private fun edge(way: Rect): Edge {
    val near = listOf(way.left, ALL - way.right, way.top, ALL - way.bottom)
    val side = near.indexOf(near.min())
    val upright = side < TWO
    return Edge(
        upright,
        far = side % TWO != NEAR,
        length = (if (upright) way.height else way.width).coerceIn(SHORTEST, ALL),
        start = if (upright) way.top else way.left,
    )
}

/** The rectangle around a way, in parts of the picture. Four numbers are left, top, width and height, more an outline. */
private fun FeedExit.box(): Rect? {
    val at = coords.map { it.toFloat() }
    if (at.size < RECT) return null
    val (left, top, width, height) = at
    if (at.size == RECT) return Rect(Offset(left, top), Size(width, height))
    val across = at.filterIndexed { index, _ -> index % TWO == NEAR }
    val down = at.filterIndexed { index, _ -> index % TWO != NEAR }
    return Rect(across.min(), down.min(), across.max(), down.max())
}

private const val REST = 0f
private const val ALL = 1f
private const val SOON = 0.2f
private val Arriving = CubicBezierEasing(SOON, REST, REST, ALL)
private const val PALE = 0.5f
private const val SMALLER = 0.08f
private const val ROUND = 18f
private const val SHORT_MS = 100
private const val BACK_MS = 180
private const val COME_MS = 460
private const val SHORTEST = 0.1f
private const val TARGET = 48
private const val THIN = 3
private const val OPEN = 5
private const val AWAY = 3
private const val HAIR = 1f
private const val SHADE = 0.45f
private const val RECT = 4
private const val TWO = 2
private const val NEAR = 0
