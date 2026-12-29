package studio.surfaces.field

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector3D
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanPoint
import studio.ui.kit.Studio
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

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

/** A child of [planView] stands with its middle on this point of the plan. */
internal fun Modifier.at(point: PlanPoint): Modifier = then(PlanSpot(point))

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
        modifier.clipToBounds().drawWithCache { paper(lines, lens, ink, names(lines, measurer, label), marks) },
    ) { children, room ->
        val placed = children.map { it.measure(Constraints(maxWidth = room.maxWidth, maxHeight = room.maxHeight)) }
        layout(room.maxWidth, room.maxHeight) {
            val map = lens.map(plan.frame, Size(room.maxWidth.toFloat(), room.maxHeight.toFloat()))
            val taken = mutableListOf<IntRect>()
            for ((index, child) in placed.withIndex()) {
                val middle = map.of(children[index].spot(plan.frame))
                val spot =
                    IntOffset(
                        (middle.x - child.width / HALF).roundToInt().coerceIn(
                            NONE,
                            (room.maxWidth - child.width).coerceAtLeast(NONE),
                        ),
                        (middle.y - child.height / HALF).roundToInt().coerceIn(
                            NONE,
                            (room.maxHeight - child.height).coerceAtLeast(NONE),
                        ),
                    )
                val place =
                    free(
                        IntRect(spot, IntSize(child.width, child.height)),
                        taken,
                        IntRect(NONE, NONE, room.maxWidth, room.maxHeight),
                    )
                taken += place
                child.place(place.topLeft)
            }
        }
    }
}

/** Two marks may want one place. The later one gives way, by the shortest step that leaves it free. */
private fun free(
    wish: IntRect,
    taken: List<IntRect>,
    room: IntRect,
): IntRect {
    val other = taken.firstOrNull(wish::overlaps) ?: return wish
    return listOf(
        IntOffset(other.right - wish.left, NONE),
        IntOffset(other.left - wish.right, NONE),
        IntOffset(NONE, other.bottom - wish.top),
        IntOffset(NONE, other.top - wish.bottom),
    ).sortedBy { abs(it.x + it.y) }
        .map(wish::translate)
        .firstOrNull { place -> place.intersect(room) == place && taken.none(place::overlaps) }
        ?: wish
}

private fun CacheDrawScope.paper(
    lines: PlanLines,
    lens: PlanLens,
    ink: ColorTokens,
    names: List<Pair<PlanPoint, TextLayoutResult>>,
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
        for ((at, name) in names) {
            val corner = map.of(at) - Offset(name.size.width / HALF, name.size.height / HALF)
            // A wall in the middle of a room must not run through its name.
            drawRect(ink.surface1, corner, name.size.toSize())
            drawText(name, topLeft = corner)
        }
        marks(map)
    }

/** A name that has no room in its own area would lie over its neighbour. Then the picture is enough. */
private fun CacheDrawScope.names(
    lines: PlanLines,
    measurer: TextMeasurer,
    style: TextStyle,
): List<Pair<PlanPoint, TextLayoutResult>> {
    val scale = PlanMap(lines.frame, size, PlanLook.whole(lines.frame)).scale
    return lines.names.mapNotNull { name ->
        val room = (name.width * scale).toInt()
        val text = measurer.measure(name.text, style, constraints = Constraints(maxWidth = room.coerceAtLeast(ONE)))
        val fits = !text.hasVisualOverflow && text.size.height <= name.depth * scale && !text.brokenWord()
        if (fits) name.middle to text else null
    }
}

private fun TextLayoutResult.brokenWord(): Boolean {
    val text = layoutInput.text
    return (ONE until lineCount).any { line -> !text[getLineStart(line) - ONE].isWhitespace() }
}

private class PlanSpot(
    val point: PlanPoint,
) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = this@PlanSpot

    override fun equals(other: Any?): Boolean = other is PlanSpot && other.point == point

    override fun hashCode(): Int = point.hashCode()
}

private fun Measurable.spot(frame: PlanFrame): PlanPoint =
    (parentData as? PlanSpot)?.point ?: PlanLook.whole(frame).let { PlanPoint(it.x.toInt(), it.y.toInt()) }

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
