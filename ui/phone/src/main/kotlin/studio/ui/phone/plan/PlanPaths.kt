package studio.ui.phone.plan

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.OpeningKind
import studio.script.model.scene.PlanMark
import studio.script.model.scene.PlanOpening
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.PlanWall
import studio.script.model.scene.sees
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private const val QUARTER_TURN = 90f
private const val RAY_STEP = 2
private const val WALL_START = 0

/** The lines of a plan in one size, built once. */
internal class PlanPaths(
    private val plan: FloorPlan,
    private val layout: PlanLayout,
    private val pane: Float,
) {
    val floor = Path()
    val walls = Path()

    /** Thin lines: the leaf and the swing of a door, the two panes of a window. */
    val fine = Path()
    val things = Path()
    val sights = Path()

    init {
        var end: PlanPoint? = null
        for (wall in plan.walls) {
            if (wall.from != end) floor.moveTo(wall.from) else floor.lineTo(wall.from)
            floor.lineTo(wall.to)
            end = wall.to
            draw(wall)
        }
        plan.areas.forEach { floor.outline(it.corners.map(layout::toPicture)) }
        for (mark in plan.marks) {
            if (mark.outline.size > POINT) things.outline(mark.outline.map(layout::toPicture))
            if (mark.look != null) sights.outline(sight(mark))
        }
    }

    private fun draw(wall: PlanWall) {
        var from = WALL_START
        for (opening in wall.openings.sortedBy(PlanOpening::start)) {
            line(walls, layout.along(wall, from), layout.along(wall, opening.start))
            from = opening.start + opening.width
            draw(opening.kind, layout.along(wall, opening.start), layout.along(wall, from))
        }
        line(walls, layout.along(wall, from), layout.toPicture(wall.to))
    }

    private fun draw(
        kind: OpeningKind,
        start: Offset,
        end: Offset,
    ) {
        val along = end - start
        // Rooms lie to the left of their walls, so a door opens to the left as well.
        val aside = Offset(along.y, -along.x)
        when (kind) {
            OpeningKind.DOOR -> {
                line(fine, start, start + aside)
                val swing = Rect(start, along.getDistance())
                val angle = Math.toDegrees(atan2(along.y, along.x).toDouble()).toFloat()
                fine.arcTo(swing, angle - QUARTER_TURN, QUARTER_TURN, forceMoveTo = true)
            }

            OpeningKind.WINDOW -> {
                val off = aside * (pane / along.getDistance())
                line(fine, start + off, end + off)
                line(fine, start - off, end - off)
            }

            OpeningKind.GAP -> {}
        }
    }

    /** What a camera or a person sees: rays to the first wall that is in the way. */
    private fun sight(mark: PlanMark): List<Offset> {
        val look = mark.look ?: return emptyList()
        val longest = look.reach ?: hypot(plan.frame.width.toDouble(), plan.frame.depth.toDouble()).roundToInt()
        val first = look.facing - look.sweep.toDouble() / TWICE
        val rays =
            (WALL_START..look.sweep step RAY_STEP).map { turn ->
                val angle = Math.toRadians(first + turn)

                fun at(distance: Int) =
                    PlanPoint(
                        mark.at.x + (sin(angle) * distance).roundToInt(),
                        mark.at.y + (cos(angle) * distance).roundToInt(),
                    )
                layout.toPicture(at(farthest(longest) { plan.sees(mark.at, at(it)) }))
            }
        return listOf(layout.toPicture(mark.at)) + rays
    }

    private fun Path.moveTo(point: PlanPoint) = layout.toPicture(point).let { moveTo(it.x, it.y) }

    private fun Path.lineTo(point: PlanPoint) = layout.toPicture(point).let { lineTo(it.x, it.y) }
}

/** The point on a wall so many centimetres from its first end. */
internal fun PlanLayout.along(
    wall: PlanWall,
    centimetres: Int,
): Offset {
    val from = toPicture(wall.from)
    val way = toPicture(wall.to) - from
    val length = way.getDistance()
    return if (length > NONE) from + way * (centimetres * scale / length) else from
}

/** The farthest of all distances up to [longest] that [free] still allows. What blocks once, blocks from there on. */
internal inline fun farthest(
    longest: Int,
    free: (Int) -> Boolean,
): Int {
    var near = WALL_START
    var far = longest.inc()
    while (far - near > POINT) {
        val middle = (near + far) / TWICE
        if (free(middle)) near = middle else far = middle
    }
    return near
}

private fun line(
    path: Path,
    from: Offset,
    to: Offset,
) {
    path.moveTo(from.x, from.y)
    path.lineTo(to.x, to.y)
}

internal fun Path.outline(corners: List<Offset>) {
    val first = corners.firstOrNull() ?: return
    moveTo(first.x, first.y)
    corners.forEach { lineTo(it.x, it.y) }
    close()
}
