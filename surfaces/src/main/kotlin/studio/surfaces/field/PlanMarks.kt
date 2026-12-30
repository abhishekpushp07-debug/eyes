package studio.surfaces.field

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanPoint
import kotlin.math.abs
import kotlin.math.roundToInt

/** A child of [planView] stands with its middle on this point of the plan. */
internal fun Modifier.at(point: PlanPoint): Modifier = then(PlanSpot(point))

/** The same for a mark that walks: only the placing asks [where] it is, so nothing is composed or measured again. */
internal fun Modifier.at(where: () -> PlanPoint): Modifier = then(PlanWalk(where))

/**
 * Around the [middle], or by the shortest step beside whatever is [taken] already. No mark leaves the [room]. Where
 * nothing is free it stays where it belongs.
 */
internal fun freePlace(
    middle: Offset,
    size: IntSize,
    taken: List<IntRect>,
    room: Constraints,
): IntRect {
    val right = (room.maxWidth - size.width).coerceAtLeast(NONE)
    val bottom = (room.maxHeight - size.height).coerceAtLeast(NONE)
    val x = (middle.x - size.width / HALF).roundToInt().coerceIn(NONE, right)
    val y = (middle.y - size.height / HALF).roundToInt().coerceIn(NONE, bottom)
    val wish = IntRect(IntOffset(x, y), size)
    if (taken.none(wish::overlaps)) return wish
    val across = taken.flatMap { listOf(it.left - size.width, it.right) }.filter { it in NONE..right } + x
    val down = taken.flatMap { listOf(it.top - size.height, it.bottom) }.filter { it in NONE..bottom } + y
    return across
        .flatMap { left -> down.map { top -> IntRect(IntOffset(left, top), size) } }
        .filter { place -> taken.none(place::overlaps) }
        .minByOrNull { abs(it.left - x) + abs(it.top - y) } ?: wish
}

private class PlanWalk(
    val where: () -> PlanPoint,
) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = this@PlanWalk
}

private class PlanSpot(
    val point: PlanPoint,
) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = this@PlanSpot

    override fun equals(other: Any?): Boolean = other is PlanSpot && other.point == point

    override fun hashCode(): Int = point.hashCode()
}

internal fun Measurable.spot(frame: PlanFrame): PlanPoint =
    (parentData as? PlanWalk)?.where?.invoke()
        ?: (parentData as? PlanSpot)?.point
        ?: PlanLook.whole(frame).let { PlanPoint(it.x.toInt(), it.y.toInt()) }

private const val NONE = 0
private const val HALF = 2f
