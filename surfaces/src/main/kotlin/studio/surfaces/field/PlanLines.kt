package studio.surfaces.field

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.Path
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.OpeningKind
import studio.script.model.scene.PlanArea
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.PlanWall

/** The lines of a plan in its own centimetres, with y down as a screen counts it. Made once and drawn at any size. */
@Stable
internal class PlanLines(
    plan: FloorPlan,
) {
    val frame: PlanFrame = plan.frame
    val areas: Path = Path().apply { plan.areas.forEach { shape(it.corners) } }
    val things: Path = Path().apply { plan.marks.filter { it.outline.size > ONE }.forEach { shape(it.outline) } }

    /** The walls with their openings left out, and a threshold where people pass a door. */
    val walls: Path = Path().apply { plan.walls.forEach { solid(it) } }
    val glass: Path = Path().apply { plan.walls.forEach { panes(it) } }
    val names: List<Name> = plan.areas.filter { it.label.isNotBlank() }.map(::name)

    /** [width] and [depth] are the room its area leaves. */
    class Name(
        val text: String,
        val middle: PlanPoint,
        val width: Int,
        val depth: Int,
    )

    private fun name(area: PlanArea): Name {
        val x = area.corners.map { it.x }
        val y = area.corners.map { it.y }
        val middle = PlanPoint((x.min() + x.max()) / HALF, (y.min() + y.max()) / HALF)
        return Name(area.label, middle, x.max() - x.min(), y.max() - y.min())
    }

    private fun Path.solid(wall: PlanWall) {
        var from = NONE
        for (opening in wall.openings.sortedBy { it.start }) {
            line(wall, from, opening.start)
            from = opening.start + opening.width
        }
        line(wall, from, wall.from.distanceTo(wall.to))
    }

    private fun Path.panes(wall: PlanWall) {
        for (opening in wall.openings) {
            if (opening.kind != OpeningKind.GAP) line(wall, opening.start, opening.start + opening.width)
        }
    }

    private fun Path.line(
        wall: PlanWall,
        from: Int,
        to: Int,
    ) {
        if (to <= from) return
        val length = wall.from.distanceTo(wall.to).toFloat()
        val across = (wall.to.x - wall.from.x) / length
        val up = (wall.to.y - wall.from.y) / length
        moveTo(wall.from.x + across * from, down(wall.from.y) - up * from)
        lineTo(wall.from.x + across * to, down(wall.from.y) - up * to)
    }

    private fun Path.shape(corners: List<PlanPoint>) {
        corners.firstOrNull()?.let { moveTo(it.x.toFloat(), down(it.y)) } ?: return
        for (corner in corners) lineTo(corner.x.toFloat(), down(corner.y))
        close()
    }

    private fun down(y: Int): Float = (frame.depth - y).toFloat()

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val HALF = 2
    }
}
