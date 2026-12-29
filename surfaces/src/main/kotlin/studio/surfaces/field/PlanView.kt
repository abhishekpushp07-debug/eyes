package studio.surfaces.field

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector3D
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toRect
import androidx.compose.ui.unit.toSize
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanPoint
import studio.ui.kit.Studio
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.min

/** How near the player stands: the whole drawing, or a closer look around one point of it. */
@Immutable
internal data class PlanLook(
    val x: Float,
    val y: Float,
    val closer: Float = WHOLE,
) {
    companion object {
        const val WHOLE = 1f

        fun whole(frame: PlanFrame) = PlanLook(frame.width / HALF, frame.depth / HALF)

        fun at(
            point: PlanPoint,
            closer: Float,
        ) = PlanLook(point.x.toFloat(), point.y.toFloat(), closer)
    }
}

/** Centimetres of the plan to pixels of the screen. The paper keeps its shape, and a closer look never leaves it. */
internal class PlanMap(
    private val frame: PlanFrame,
    size: Size,
    look: PlanLook,
) {
    val closer: Float = look.closer
    val scale: Float = min(size.width / frame.width, size.height / frame.depth) * look.closer
    private val left = edge(size.width, frame.width * scale, look.x * scale)
    private val top = edge(size.height, frame.depth * scale, (frame.depth - look.y) * scale)

    fun of(point: PlanPoint): Offset = Offset(left + point.x * scale, top + (frame.depth - point.y) * scale)

    private fun edge(
        room: Float,
        paper: Float,
        center: Float,
    ): Float = if (paper <= room) (room - paper) / HALF else (room / HALF - center).coerceIn(room - paper, START)
}

/** Moves the look without composing anything again: only the drawing and the places read it. */
@Stable
internal class PlanLens(
    first: PlanLook,
) {
    private val look = Animatable(first, lookVector)
    private var room = Size.Zero

    /** Where it is going. What stands on the paper is measured for this, once and not in every frame. */
    var goal: PlanLook by mutableStateOf(first)
        private set

    /** Where the marks lie. Placing writes it and only drawing reads it. */
    var taken: List<IntRect> by mutableStateOf(emptyList())

    /** Half a name is worse than none: one that a mark covers or the edge cuts is left out. */
    fun shows(name: Rect): Boolean {
        val whole = name.left >= START && name.top >= START && name.right <= room.width && name.bottom <= room.height
        return whole && taken.none { it.toRect().overlaps(name) }
    }

    /** Where everything stands at this moment. Whoever draws or places with it follows the look. */
    fun map(
        frame: PlanFrame,
        size: Size = room,
    ): PlanMap {
        room = size
        return PlanMap(frame, size, look.value)
    }

    suspend fun to(
        next: PlanLook,
        still: Boolean,
    ) {
        goal = next
        if (still) look.snapTo(next) else look.animateTo(next, MotionTokens.timed(TRAVEL))
    }
}

/** Takes the lens there in one calm move. With reduced motion it stands there at once. */
@Composable
internal fun follow(
    lens: PlanLens,
    look: PlanLook,
) {
    val still = Studio.reduceMotion
    LaunchedEffect(lens, look, still) { lens.to(look, still) }
}

/** The title's own plan. [marks] is drawn over it, [content] stands on it. */
@Composable
internal fun planView(
    plan: FloorPlan,
    lens: PlanLens,
    modifier: Modifier,
    marks: DrawScope.(PlanMap) -> Unit,
    content: @Composable () -> Unit,
) {
    val ink = Studio.colors
    val type = Studio.type.bodySmall
    val measurer = rememberTextMeasurer()
    val lines = remember(plan) { PlanLines(plan) }
    val label = remember(type, ink) { type.copy(color = ink.onSurfaceMedium, textAlign = TextAlign.Center) }
    Layout(
        content,
        modifier.clipToBounds().drawWithCache {
            paper(
                lines,
                lens,
                ink,
                names(lines, lens.goal, measurer, label),
                marks,
            )
        },
    ) { children, room ->
        val placed = children.map { it.measure(Constraints(maxWidth = room.maxWidth, maxHeight = room.maxHeight)) }
        layout(room.maxWidth, room.maxHeight) {
            val map = lens.map(plan.frame, Size(room.maxWidth.toFloat(), room.maxHeight.toFloat()))
            val taken = mutableListOf<IntRect>()
            for ((index, child) in placed.withIndex()) {
                val middle = map.of(children[index].spot(plan.frame))
                val place = freePlace(middle, IntSize(child.width, child.height), taken, room)
                taken += place
                child.place(place.topLeft)
            }
            lens.taken = taken
        }
    }
}

private fun CacheDrawScope.paper(
    lines: PlanLines,
    lens: PlanLens,
    ink: ColorTokens,
    names: List<Pair<PlanLines.Name, TextLayoutResult>>,
    marks: DrawScope.(PlanMap) -> Unit,
): DrawResult =
    onDrawBehind {
        val map = lens.map(lines.frame, size)
        val origin = map.of(PlanPoint(NONE, lines.frame.depth))
        withTransform({
            translate(origin.x, origin.y)
            scale(map.scale, map.scale, Offset.Zero)
        }) {
            fun pen(width: Int) = Stroke(width.dp.toPx() / map.scale)
            drawPath(lines.areas, ink.surface1)
            drawPath(lines.areas, ink.outline, style = pen(HAIR))
            drawPath(lines.things, ink.surface3)
            drawPath(lines.walls, ink.onSurfaceHigh, style = pen(WALL))
            drawPath(lines.glass, ink.onSurfaceMedium, style = pen(HAIR))
        }
        for ((area, name) in names) {
            val corner = map.of(area.middle) - Offset(name.size.width / HALF, name.size.height / HALF)
            if (!area.holds(name, map.scale) || !lens.shows(Rect(corner, name.size.toSize()))) continue
            // A wall in the middle of a room must not run through its name.
            drawRect(ink.surface1, corner, name.size.toSize())
            drawText(name, topLeft = corner)
        }
        marks(map)
    }

/** A name that has no room in its own area would lie over its neighbour. Then the picture is enough. */
private fun CacheDrawScope.names(
    lines: PlanLines,
    look: PlanLook,
    measurer: TextMeasurer,
    style: TextStyle,
): List<Pair<PlanLines.Name, TextLayoutResult>> {
    val scale = PlanMap(lines.frame, size, look).scale
    return lines.names.mapNotNull { name ->
        val room = (name.width * scale).toInt()
        val text = measurer.measure(name.text, style, constraints = Constraints(maxWidth = room.coerceAtLeast(ONE)))
        val fits = !text.hasVisualOverflow && name.holds(text, scale) && !text.brokenWord()
        if (fits) name to text else null
    }
}

private fun PlanLines.Name.holds(
    text: TextLayoutResult,
    scale: Float,
): Boolean = text.size.width <= width * scale && text.size.height <= depth * scale

private fun TextLayoutResult.brokenWord(): Boolean {
    val text = layoutInput.text
    return (ONE until lineCount).any { line -> !text[getLineStart(line) - ONE].isWhitespace() }
}

private val lookVector =
    TwoWayConverter<PlanLook, AnimationVector3D>(
        { AnimationVector3D(it.x, it.y, it.closer) },
        { PlanLook(it.v1, it.v2, it.v3) },
    )

private const val START = 0f
private const val NONE = 0
private const val ONE = 1
private const val HALF = 2f
private const val HAIR = 1
private const val WALL = 3
private const val TRAVEL = 700
