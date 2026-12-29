package studio.surfaces.hearing

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import studio.ui.kit.tokens.ColorTokens

/** One person as a quiet shape. All of it is made once for a size; standing up and the light only move and fade it. */
private class Figure(
    size: Size,
    place: Place,
    colors: ColorTokens,
    val presence: Presence,
) {
    private val unit = size.height * place.spot.size
    private val head = Offset(place.x * size.width, place.spot.y * size.height)
    private val shape =
        Path().apply {
            addOval(Rect(head, unit * HEAD))
            val half = unit * SHOULDERS
            val top = head.y + unit * NECK
            val round = CornerRadius(half * SLOPE, half * SLOPE)
            val foot = if (place.spot == Spot.BENCH) BENCH_FOOT else HEM
            addRoundRect(RoundRect(Rect(head.x - half, top, head.x + half, foot * size.height), round, round))
        }
    private val chair =
        if (place.spot == Spot.NEAR_CHAIR || place.spot == Spot.FAR_CHAIR) {
            val half = unit * CHAIR
            val top = head.y + unit * CHAIR_TOP
            val round = CornerRadius(half * CHAIR_SLOPE, half * CHAIR_SLOPE)
            Path().apply {
                addRoundRect(
                    RoundRect(Rect(head.x - half, top, head.x + half, top + size.height), round, round),
                )
            }
        } else {
            null
        }
    private val wood = colors.paper.copy(alpha = WOOD).compositeOver(colors.onPaper)
    private val radius = unit * GLOW
    private val glow = Brush.radialGradient(listOf(colors.paper.copy(alpha = LAMP), Color.Transparent), head, radius)
    private val dim = colors.paper.copy(alpha = SHADE).compositeOver(colors.onPaper)
    private val light = colors.paper

    fun light(scope: DrawScope) = scope.drawCircle(glow, radius, head, alpha = presence.lit.value)

    fun person(scope: DrawScope) {
        if (chair != null) scope.drawPath(chair, wood)
        scope.translate(top = -presence.up.value * unit * RISE) {
            drawPath(shape, dim)
            drawPath(shape, light, alpha = presence.lit.value)
        }
    }
}

/** A plain piece of furniture with a lit upper edge, wide enough for those behind it. */
private class Desk(
    size: Size,
    places: List<Place>,
    colors: ColorTokens,
    shape: DeskShape,
) {
    private val half = size.height * shape.reach
    private val left = places.minOf { it.x } * size.width - half
    private val from = Offset(left, shape.top * size.height)
    private val area = Size(places.maxOf { it.x } * size.width + half - left, (shape.foot - shape.top) * size.height)
    private val edge = Size(area.width, size.height * EDGE)
    private val wood = colors.paper.copy(alpha = WOOD).compositeOver(colors.onPaper)
    private val lit = colors.paper.copy(alpha = WOOD_EDGE).compositeOver(colors.onPaper)
    private val leg = Size(size.height * LEG, size.height)
    private val inset = size.height * LEG
    private val legs = shape == DeskShape.TABLE

    fun draw(scope: DrawScope) {
        if (legs) {
            scope.drawRect(wood, Offset(from.x + inset, from.y), leg)
            scope.drawRect(wood, Offset(from.x + area.width - inset - leg.width, from.y), leg)
        }
        scope.drawRect(wood, from, area)
        scope.drawRect(lit, from, edge)
    }
}

/** Upper edge, lower edge and half the width, as parts of the strip's height. */
private enum class DeskShape(
    val top: Float,
    val foot: Float,
    val reach: Float,
) {
    BENCH(BENCH_TOP, BENCH_FOOT, BENCH_REACH),
    SIDE(SIDE_TOP, END, SIDE_REACH),
    TABLE(TABLE_TOP, TABLE_FOOT, TABLE_REACH),
}

/** Those who sit in one place, from the wall to the rail, with what stands before them. */
private class Layer(
    val people: List<Figure>,
    val desk: Desk?,
) {
    fun draw(scope: DrawScope) {
        for (one in people.indices) people[one].light(scope)
        for (one in people.indices) people[one].person(scope)
        desk?.draw(scope)
    }
}

/** From the back of the room to the front: the bench, the other side and the witness, then his own side with its back to him. */
internal fun Modifier.drawnRoom(
    plan: RoomPlan,
    present: List<Presence>,
    colors: ColorTokens,
): Modifier =
    drawWithCache {
        val layers = Spot.entries.map { layer(it, plan, present, colors) }
        val table = Desk(size, listOf(Place(MIDDLE, Spot.NEAR_CHAIR, END)), colors, DeskShape.TABLE)
        val floor = colors.paper.copy(alpha = FLOOR).compositeOver(colors.onPaper)
        onDrawBehind {
            drawRect(floor, Offset(START, size.height * HORIZON), size)
            for (at in layers.indices) layers[at].draw(this)
            if (plan.across) table.draw(this)
            drawRect(colors.onPaper, Offset(START, size.height * RAIL), size)
        }
    }

private fun CacheDrawScope.layer(
    spot: Spot,
    plan: RoomPlan,
    present: List<Presence>,
    colors: ColorTokens,
): Layer {
    val seated = plan.places.withIndex().filter { it.value.spot == spot }
    val desk =
        when (spot) {
            Spot.BENCH -> DeskShape.BENCH
            Spot.THEIRS, Spot.WITNESS -> DeskShape.SIDE
            else -> null
        }
    return Layer(
        seated.map { (at, place) -> Figure(size, place, colors, present[at]) },
        desk?.takeIf { seated.isNotEmpty() }?.let { shape -> Desk(size, seated.map { it.value }, colors, shape) },
    )
}

/** On a picture the names need a dark ground to stand on. */
internal fun Modifier.lowerThird(colors: ColorTokens): Modifier =
    drawWithCache {
        val shade = Brush.verticalGradient(SCRIM_FROM to Color.Transparent, END to colors.onPaper)
        onDrawBehind { drawRect(shade) }
    }

internal const val BENCH_FOOT = 0.5f
private const val BENCH_TOP = 0.29f
private const val BENCH_REACH = 0.42f
private const val SIDE_TOP = 0.66f
private const val SIDE_REACH = 0.32f
private const val TABLE_TOP = 0.64f
private const val TABLE_FOOT = 0.7f
private const val TABLE_REACH = 0.46f
private const val LEG = 0.03f
private const val HORIZON = 0.5f
private const val RAIL = 0.85f
private const val MIDDLE = 0.5f
private const val HEAD = 0.09f
private const val NECK = 0.115f
private const val SHOULDERS = 0.19f
private const val SLOPE = 0.8f
private const val CHAIR = 0.225f
private const val CHAIR_TOP = 0.15f
private const val CHAIR_SLOPE = 0.3f
private const val HEM = 1.3f
private const val RISE = 0.12f
private const val GLOW = 0.5f
private const val EDGE = 0.015f
private const val LAMP = 0.28f
private const val SHADE = 0.3f
private const val WOOD = 0.14f
private const val WOOD_EDGE = 0.36f
private const val FLOOR = 0.05f
private const val SCRIM_FROM = 0.35f
