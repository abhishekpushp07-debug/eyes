package studio.surfaces.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlanPoint
import studio.script.model.story.FieldRun.Event
import studio.ui.kit.tokens.ColorTokens
import kotlin.math.PI
import kotlin.math.atan2

/** Close is close, but two people never stand on one spot. */
internal fun Offset.apart(
    other: Offset,
    gap: Float,
): Offset {
    val far = (this - other).getDistance()
    return if (far == NOTHING || far >= gap) this else other + (this - other) * (gap / far)
}

private const val NOTHING = 0f

/** The two people on the plan, and the way they have come. A shape for each, so that no colour has to be told apart. */
internal class Figures(
    private val walk: Walk,
    private val plan: FloorPlan,
    private val ink: ColorTokens,
) {
    fun DrawScope.draw(
        map: PlanMap,
        age: Float,
    ) {
        val path = walk.path.mapNotNull { plan.spot(it) }
        trail(path.map(map::of))
        val he = walk.spot?.let { plan.spot(it) } ?: return
        val me = behind(path)
        val gap = DOT.dp.toPx() * (map.closer + HALF)
        val foot = if (walk.lost) map.of(me) else map.of(me).apart(map.of(he), gap)
        if (walk.lost) ring(map.of(he), age) else dot(map, he, me)
        arrow(foot, map.of(path.last()))
    }

    /** The player stands on the last leg: close to the corner or well behind it. At the first corner he comes from below. */
    private fun behind(path: List<PlanPoint>): PlanPoint {
        val here = path.last()
        val from = path.getOrNull(path.lastIndex - ONE) ?: PlanPoint(here.x, FLOOR)
        val part = if (walk.close == true) CLOSE else BACK
        return PlanPoint(from.x + ((here.x - from.x) * part).toInt(), from.y + ((here.y - from.y) * part).toInt())
    }

    private fun DrawScope.trail(spots: List<Offset>) {
        val dash = DASH.dp.toPx()
        val line = Path()
        spots.firstOrNull()?.let { line.moveTo(it.x, it.y) }
        for (spot in spots) line.lineTo(spot.x, spot.y)
        val pen = Stroke(PEN.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
        drawPath(line, ink.onSurfaceMedium, style = pen)
    }

    /** Larger the closer the player is. When he looks back, his eyes are drawn on the player. */
    private fun DrawScope.dot(
        map: PlanMap,
        he: PlanPoint,
        me: PlanPoint,
    ) {
        val spot = map.of(he)
        val radius = DOT.dp.toPx() * map.closer
        if (walk.told.any { it.event == Event.LOOKED }) {
            val angle = spot.angleTo(map.of(me))
            val reach = radius * EYES
            val corner = Offset(spot.x - reach, spot.y - reach)
            drawArc(ink.danger, angle - SWEEP / HALF, SWEEP, true, corner, Size(reach * HALF, reach * HALF), LIGHT)
        }
        drawCircle(ink.surface0, radius + PEN.dp.toPx(), spot)
        drawCircle(ink.accent, radius, spot)
    }

    private fun DrawScope.ring(
        spot: Offset,
        age: Float,
    ) {
        val radius = DOT.dp.toPx() * (RING + age)
        drawCircle(ink.accent, radius, spot, FULL - age * FAINT, Stroke(PEN.dp.toPx()))
    }

    private fun DrawScope.arrow(
        me: Offset,
        to: Offset,
    ) {
        val size = DOT.dp.toPx()
        val shape =
            Path().apply {
                moveTo(me.x + size, me.y)
                lineTo(me.x - size, me.y - size * SLIM)
                lineTo(me.x - size / HALF, me.y)
                lineTo(me.x - size, me.y + size * SLIM)
                close()
            }
        rotate(me.angleTo(to), me) { drawPath(shape, ink.onSurfaceHigh) }
    }

    private fun Offset.angleTo(other: Offset): Float = (atan2(other.y - y, other.x - x) * HALF_TURN / PI).toFloat()

    private companion object {
        const val FLOOR = 0
        const val ONE = 1
        const val CLOSE = 0.72f
        const val BACK = 0.3f
        const val DASH = 5
        const val PEN = 2
        const val DOT = 8
        const val EYES = 5f
        const val SWEEP = 52f
        const val LIGHT = 0.35f
        const val RING = 1.4f
        const val FULL = 1f
        const val FAINT = 0.55f
        const val HALF = 2
        const val SLIM = 0.8f
        const val HALF_TURN = 180
    }
}
