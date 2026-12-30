package studio.surfaces.field

import studio.script.model.scene.FloorPlan
import studio.script.model.scene.OpeningKind
import studio.script.model.scene.PlanOpening
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.PlanWall
import studio.script.model.scene.sees
import kotlin.math.roundToInt

/** Where a door stands on the drawing: the middle of its opening. */
internal fun FloorPlan.door(id: String): PlanPoint? {
    val wall = walls.firstOrNull { it.has(id) } ?: return null
    val door = wall.openings.first { it.id == id }
    val part = (door.start + door.width / HALF) / wall.from.distanceTo(wall.to)
    return PlanPoint(between(wall.from.x, wall.to.x, part), between(wall.from.y, wall.to.y, part))
}

/** The shortest way on foot around the walls. A straight line where they leave none. Empty without such a door. */
internal fun FloorPlan.route(
    from: PlanPoint,
    door: String,
): List<PlanPoint> {
    val to = door(door) ?: return emptyList()
    val solid = without { it.kind != OpeningKind.GAP }
    // The last step ends on the wall of the door itself. Rounded to a centimetre it may lie behind it.
    val last = FloorPlan(id, frame, solid.walls.filterIndexed { index, _ -> !walls[index].has(door) })
    val left = (corners() + to).toMutableSet() - from
    return shortest(from, to, left) { here, next -> (if (next == to) last else solid).sees(here, next) }
}

/** The point of a way after this [part] of it. The way ends so many centimetres [before] its last point. */
internal fun List<PlanPoint>.along(
    part: Float,
    before: Int = NONE,
): PlanPoint {
    val legs = zipWithNext()
    val length = legs.sumOf { (from, to) -> from.distanceTo(to) }
    var left = (length - before).coerceAtLeast(NONE) * part.coerceIn(START, FULL)
    for ((from, to) in legs) {
        val leg = from.distanceTo(to)
        if (left < leg) return PlanPoint(between(from.x, to.x, left / leg), between(from.y, to.y, left / leg))
        left -= leg
    }
    return last()
}

private fun shortest(
    from: PlanPoint,
    to: PlanPoint,
    spots: Set<PlanPoint>,
    open: (PlanPoint, PlanPoint) -> Boolean,
): List<PlanPoint> {
    val ways = mutableMapOf(from to listOf(from))
    val lengths = mutableMapOf(from to NONE)
    val left = (spots + from).toMutableSet()
    while (true) {
        val here = left.filter(lengths::containsKey).minByOrNull(lengths::getValue) ?: return listOf(from, to)
        if (here == to) return ways.getValue(to)
        left -= here
        for (next in left) {
            val length = lengths.getValue(here) + here.distanceTo(next)
            if (length >= (lengths[next] ?: Int.MAX_VALUE) || !open(here, next)) continue
            lengths[next] = length
            ways[next] = ways.getValue(here) + next
        }
    }
}

/** Steps aside from every end of a wall, as wide as a person keeps from a corner. */
private fun FloorPlan.corners(): List<PlanPoint> {
    val aside = maxOf(frame.width, frame.depth) / ASIDE
    val steps = listOf(-aside, aside)
    return walls
        .flatMap { listOf(it.from, it.to) }
        .distinct()
        .flatMap { end -> steps.flatMap { x -> steps.map { y -> PlanPoint(end.x + x, end.y + y) } } }
        .filter { it.x in NONE..frame.width && it.y in NONE..frame.depth }
}

private fun FloorPlan.without(shut: (PlanOpening) -> Boolean): FloorPlan =
    FloorPlan(id, frame, walls.map { PlanWall(it.id, it.from, it.to, it.openings.filterNot(shut)) })

private fun PlanWall.has(id: String): Boolean = openings.any { it.id == id }

private fun between(
    from: Int,
    to: Int,
    part: Float,
): Int = (from + (to - from) * part).roundToInt()

private const val NONE = 0
private const val START = 0f
private const val FULL = 1f
private const val HALF = 2f
private const val ASIDE = 30
