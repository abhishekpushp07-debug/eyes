package studio.script.model.scene

private const val HALF = 2
private const val START = 0.0
private const val END = 1.0
private const val PARALLEL = 0L

/** Degrees clockwise from the top of the drawing. Strict arithmetic gives the same degree on every device. */
public fun PlanPoint.directionTo(other: PlanPoint): Int {
    val turn = StrictMath.atan2((other.x - x).toDouble(), (other.y - y).toDouble())
    return StrictMath
        .toDegrees(turn)
        .let(StrictMath::rint)
        .toInt()
        .mod(FULL_TURN)
}

/** Walls block the view, windows and gaps let it through. A door does when its id is in [open]. */
public fun FloorPlan.sees(
    from: PlanPoint,
    to: PlanPoint,
    open: Set<String> = emptySet(),
): Boolean =
    walls.none { wall ->
        val met = wall.met(from, to)
        met != null &&
            wall.openings.none { it.clear(open) && met.start >= it.start && met.endInclusive <= it.start + it.width }
    }

/** The same with a direction, a width of view and a reach, as a camera or a person on watch has them. */
public fun FloorPlan.sees(
    from: PlanPoint,
    look: PlanLook,
    to: PlanPoint,
    open: Set<String> = emptySet(),
): Boolean {
    if (from == to) return true
    val aside = (from.directionTo(to) - look.facing + FULL_TURN / HALF).mod(FULL_TURN) - FULL_TURN / HALF
    val near = look.reach == null || from.distanceTo(to) <= look.reach
    return near && aside * HALF in -look.sweep..look.sweep && sees(from, to, open)
}

private fun PlanOpening.clear(open: Set<String>): Boolean = kind != OpeningKind.DOOR || id in open

/**
 * What the line of sight meets of this wall, as distances from its first end: one point, or a stretch when it runs along
 * the wall. A point on the wall itself belongs to both of its sides. What hangs on one side stands a little before it.
 */
private fun PlanWall.met(
    eye: PlanPoint,
    seen: PlanPoint,
): ClosedFloatingPointRange<Double>? {
    val across = cross(eye, seen, from, to)
    if (across == PARALLEL) return lengthwise(eye, seen)
    val sight = cross(eye, from, from, to).toDouble() / across
    val along = cross(eye, from, eye, seen).toDouble() / across
    val at = along * from.distanceTo(to)
    return (at..at).takeIf { sight > START && sight < END && along in START..END }
}

/** Along its length a wall blocks only when it stands between the two. What hangs on it is on one side of it. */
private fun PlanWall.lengthwise(
    eye: PlanPoint,
    seen: PlanPoint,
): ClosedFloatingPointRange<Double>? {
    val length = along(to)
    if (cross(from, to, from, eye) != PARALLEL) return null
    val ends = listOf(along(eye), along(seen))
    return (START..Double.MAX_VALUE).takeIf { length > PARALLEL && ends.min() < PARALLEL && ends.max() > length }
}

/** How far [point] lies along the wall, times the length of the wall. */
private fun PlanWall.along(point: PlanPoint): Long =
    (to.x - from.x).toLong() * (point.x - from.x) + (to.y - from.y).toLong() * (point.y - from.y)

/** Twice the area between the steps a to b and c to d. Whole numbers decide which side a point lies on. */
private fun cross(
    a: PlanPoint,
    b: PlanPoint,
    c: PlanPoint,
    d: PlanPoint,
): Long = (b.x - a.x).toLong() * (d.y - c.y) - (b.y - a.y).toLong() * (d.x - c.x)
