package studio.surfaces.hearing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import studio.ui.kit.tokens.ColorTokens

/** The colours of a dim room: people are darker than the wall, and whatever the lamp reaches is warm. */
internal class RoomTones(
    colors: ColorTokens,
) {
    val dark: Color = lerp(colors.onPaper, Color.Black, DEPTH)
    val night: Color = colors.onPaper
    val warm: Color = lerp(colors.paper, RecordInk(colors).flag, WARMTH)
    val wall: Color = tone(WALL)
    val corner: Color = tone(CORNER)
    val floor: Color = tone(FLOOR)
    val wood: Color = tone(WOOD)
    val top: Color = tone(TOP)
    val seam: Color = colors.onPaper.copy(alpha = SEAM)

    private fun tone(part: Float) = lerp(night, warm, part)

    private companion object {
        const val DEPTH = 0.45f
        const val WARMTH = 0.22f
        const val WALL = 0.27f
        const val CORNER = 0.1f
        const val FLOOR = 0.07f
        const val WOOD = 0.13f
        const val TOP = 0.3f
        const val SEAM = 0.55f
    }
}

/**
 * One person as a dark outline before the wall. The light falls on the room around that person and only catches the edge.
 * [from] is where the lamp is, seen from the head: the rim lies on that side. [up] is how somebody moves whose turn it is.
 */
@Suppress("LongParameterList")
internal class Figure(
    private val outline: Path,
    private val unit: Float,
    private val from: Offset,
    private val up: Offset,
    private val tones: RoomTones,
    val presence: Presence,
) {
    fun draw(scope: DrawScope) =
        scope.translate(presence.up.value * unit * up.x, presence.up.value * unit * up.y) {
            drawPath(outline, tones.warm, alpha = FAINT + (END - FAINT) * presence.lit.value)
            translate(-from.x * RIM * unit, -from.y * RIM * unit) { drawPath(outline, tones.dark) }
        }
}

/** The light of one lamp above a seat: a beam with a soft edge, and a pool where it meets the wall. */
internal class Beam(
    size: Size,
    x: Float,
    height: ClosedFloatingPointRange<Float>,
    private val tones: RoomTones,
    private val presence: Presence,
) {
    private val foot = height.endInclusive * size.height

    private val rays =
        List(RAYS) { ray ->
            val spread = END - ray * END / RAYS
            val above = size.height * BEAM_TOP * spread
            val below = size.height * BEAM_FOOT * spread
            Path().apply {
                moveTo(x - above, height.start * size.height)
                lineTo(x + above, height.start * size.height)
                lineTo(x + below, foot)
                lineTo(x - below, foot)
                close()
            }
        }
    private val middle = Offset(x, foot * POOL_HEIGHT)
    private val radius = size.height * POOL
    private val pool =
        Brush.radialGradient(
            listOf(tones.warm.copy(alpha = POOL_LIGHT), Color.Transparent),
            middle,
            radius,
        )

    fun draw(scope: DrawScope) {
        val lit = presence.lit.value
        if (lit == START) return
        for (ray in rays.indices) scope.drawPath(rays[ray], tones.warm, alpha = lit * RAY_LIGHT)
        scope.drawCircle(pool, radius, middle, alpha = lit)
    }
}

/**
 * A piece of furniture: a top that one looks down on, a lit front edge, a front of boards. The lamp above it warms the top.
 * It is as wide as the [seats] behind it need.
 */
internal class Desk(
    private val size: Size,
    seats: ClosedFloatingPointRange<Float>,
    shape: DeskShape,
    private val tones: RoomTones,
    private val lit: List<Presence>,
) {
    private val x = (seats.start + seats.endInclusive) * MIDDLE
    private val half = size.height * shape.reach + (seats.endInclusive - seats.start) * MIDDLE
    private val edge = size.height * shape.top
    private val back = edge - size.height * shape.depth
    private val foot = size.height * shape.foot
    private val top =
        Path().apply {
            moveTo(x - half * FAR, back)
            lineTo(x + half * FAR, back)
            lineTo(x + half, edge)
            lineTo(x - half, edge)
            close()
        }
    private val board = Size(half + half, size.height * BOARD)
    private val front = Size((half + half) * INSET, foot - edge)
    private val boards = shape.boards

    private val leg = Size(size.height * LEG, size.height)
    private val legs =
        if (shape ==
            DeskShape.TABLE
        ) {
            floatArrayOf(x - half * INSET, x + half * INSET - leg.width)
        } else {
            floatArrayOf()
        }

    fun draw(scope: DrawScope) {
        for (at in legs.indices) scope.drawRect(tones.wood, Offset(legs[at], edge), leg)
        var warmth = START
        for (at in lit.indices) warmth = maxOf(warmth, lit[at].lit.value)
        scope.drawRect(tones.wood, Offset(x - front.width * MIDDLE, edge), front)
        for (seam in ONE until boards) {
            val at = x - front.width * MIDDLE + front.width * seam / boards
            scope.drawLine(tones.seam, Offset(at, edge + board.height), Offset(at, foot), size.height * THIN)
        }
        scope.drawPath(top, tones.top)
        scope.drawPath(top, tones.warm, alpha = warmth * TOP_LIGHT)
        scope.drawRect(tones.wood, Offset(x - half, edge), board)
        scope.drawRect(
            tones.warm,
            Offset(x - half, edge),
            Size(board.width, size.height * THIN),
            alpha =
                EDGE_LIGHT + warmth * EDGE_LIGHT,
        )
    }
}

/** Front edge, depth of the top, lower end and half the width, as parts of the strip's height. */
internal enum class DeskShape(
    val top: Float,
    val depth: Float,
    val foot: Float,
    val reach: Float,
    val boards: Int,
) {
    BENCH(BENCH_TOP, SHALLOW, BENCH_FOOT, BENCH_REACH, BENCH_BOARDS),
    SIDE(SIDE_TOP, SHALLOW, END, SIDE_REACH, SIDE_BOARDS),
    TABLE(TABLE_TOP, DEEP_TOP, TABLE_FOOT, TABLE_REACH, ONE),
}

internal const val BENCH_FOOT = 0.54f
internal const val BENCH_TOP = 0.33f
private const val BENCH_REACH = 0.46f
private const val BENCH_BOARDS = 5
private const val SIDE_TOP = 0.68f
private const val SIDE_REACH = 0.34f
private const val SIDE_BOARDS = 3
private const val TABLE_TOP = 0.68f
private const val TABLE_FOOT = 0.74f
private const val TABLE_REACH = 0.5f
private const val SHALLOW = 0.045f
private const val DEEP_TOP = 0.1f
private const val BOARD = 0.035f
private const val INSET = 0.94f
private const val FAR = 0.93f
internal const val THIN = 0.01f
private const val RIM = 0.055f
private const val FAINT = 0.16f
private const val RAYS = 9
private const val BEAM_TOP = 0.12f
private const val BEAM_FOOT = 0.36f
private const val RAY_LIGHT = 0.026f
private const val POOL = 0.42f
private const val POOL_HEIGHT = 0.55f
private const val POOL_LIGHT = 0.34f
private const val TOP_LIGHT = 0.75f
private const val EDGE_LIGHT = 0.3f
private const val LEG = 0.035f
private const val MIDDLE = 0.5f
