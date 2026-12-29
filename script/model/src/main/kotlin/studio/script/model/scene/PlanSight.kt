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
        val at = wall.crossing(from, to)
        at != null && wall.openings.none { it.clear(open) && at >= it.start && at <= it.start + it.width }
    }

/** The same with a direction, a width of view and a reach, as a camera or a person on watch has them. */
public fun FloorPlan.sees(
    from: PlanPoint,
    look: PlanLook,
    to: PlanPoint,
    open: Set<String> = emptySet(),
): Boolean {
    val aside = (from.directionTo(to) - look.facing + FULL_TURN / HALF).mod(FULL_TURN) - FULL_TURN / HALF
    val near = look.reach == null || from.distanceTo(to) <= look.reach
    return near && aside * HALF in -look.sweep..look.sweep && sees(from, to, open)
}

private fun PlanOpening.clear(open: Set<String>): Boolean = kind != OpeningKind.DOOR || id in open

/** Distance from the first end of the wall to the place where the line of sight goes through it. */
private fun PlanWall.crossing(
    eye: PlanPoint,
    seen: PlanPoint,
): Double? {
    val across = cross(eye, seen, from, to)
    if (across == PARALLEL) return null
    val sight = cross(eye, from, from, to).toDouble() / across
    val along = cross(eye, from, eye, seen).toDouble() / across
    // Something that hangs on this very wall is still seen from its own side.
    return (along * from.distanceTo(to)).takeIf { sight > START && sight < END && along in START..END }
}

/** Twice the area between the steps a to b and c to d. Whole numbers decide which side a point lies on. */
private fun cross(
    a: PlanPoint,
    b: PlanPoint,
    c: PlanPoint,
    d: PlanPoint,
): Long = (b.x - a.x).toLong() * (d.y - c.y) - (b.y - a.y).toLong() * (d.x - c.x)
