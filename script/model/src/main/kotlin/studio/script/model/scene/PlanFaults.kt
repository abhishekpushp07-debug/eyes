package studio.script.model.scene

private const val POINT = 1
private const val FACE = 3
private const val NOTHING = 0

/** What can be written into a binding, such as `hotspot(room, by-door)`. */
private val written = Regex("[A-Za-z0-9_-]+")

/** Reads as a list for the person who drew the plan, never as an exception for the player. */
internal class PlanFaults(
    private val plan: FloorPlan,
) {
    private val floor = plan.frame

    fun all(): List<String> =
        frame() + plan.walls.flatMap(::wall) + plan.areas.flatMap(::area) + marks() + repeated() + mute()

    private fun frame(): List<String> =
        listOfNotNull(
            "${plan.id}: the floor needs a width, a depth and a height"
                .takeIf { minOf(floor.width, floor.depth, floor.height) <= NOTHING },
            "${plan.id}: north lies between 0 and 359".takeIf { floor.north !in NOTHING until FULL_TURN },
        )

    private fun wall(wall: PlanWall): List<String> {
        val length = wall.from.distanceTo(wall.to)
        val openings = wall.openings.sortedBy(PlanOpening::start)
        val outside =
            openings.filter {
                it.width <= NOTHING || it.start < NOTHING ||
                    it.start.toLong() + it.width > length
            }
        val overlapping =
            openings.zipWithNext().filter { (first, next) ->
                first.start.toLong() + first.width >
                    next.start
            }
        return listOfNotNull("${wall.id}: the wall has no length".takeIf { length == NOTHING }) +
            outside(wall.id, listOf(wall.from, wall.to)) +
            outside.map { "${it.id}: the opening does not fit into ${wall.id}" } +
            overlapping.map { (first, next) -> "${next.id}: the opening overlaps ${first.id}" }
    }

    private fun area(area: PlanArea): List<String> =
        outside(area.id, area.corners) +
            listOfNotNull("${area.id}: an area needs three corners".takeIf { area.corners.size < FACE })

    private fun marks(): List<String> =
        plan.marks.flatMap { mark ->
            val shaped = mark.outline.size == POINT || mark.outline.size >= FACE
            val look = mark.look
            val seen = look == null || (look.facing in NOTHING until FULL_TURN && look.sweep in POINT..FULL_TURN)
            outside(mark.id, mark.outline) +
                listOfNotNull(
                    "${mark.id}: one corner is a point, an outline needs three".takeIf { !shaped },
                    "${mark.id}: it looks nowhere".takeIf { !seen || (look?.reach ?: POINT) <= NOTHING },
                )
        }

    private fun outside(
        id: String,
        points: List<PlanPoint>,
    ): List<String> =
        points
            .filter { it.x !in NOTHING..floor.width || it.y !in NOTHING..floor.depth }
            .map { "$id: ${it.x}, ${it.y} lies outside the floor" }

    private fun mute(): List<String> {
        val openings = plan.walls.flatMap(PlanWall::openings).associate { it.id to it.label }
        return (openings + plan.areas.associate { it.id to it.label } + plan.marks.associate { it.id to it.label })
            .withoutLabel()
    }

    private fun repeated(): List<String> {
        val ids = plan.walls.flatMap { wall -> wall.openings.map(PlanOpening::id) + wall.id }
        return (ids + plan.areas.map(PlanArea::id) + plan.marks.map(PlanMark::id)).repeatedNames()
    }
}

/** A screen reader speaks the label, and nobody can choose between two parts without one. */
internal fun Map<String, String>.withoutLabel(): List<String> =
    filterValues(String::isBlank).keys.map { "$it: it needs a label" }

/** A name that stands for two things, or for none, points at nothing. */
internal fun List<String>.repeatedNames(): List<String> =
    groupingBy { it }
        .eachCount()
        .filter { (name, count) -> !name.matches(written) || count > POINT }
        .map { (name, count) ->
            if (count >
                POINT
            ) {
                "'$name': a name stands for exactly one thing"
            } else {
                "'$name': a name has letters, digits, - and _"
            }
        }
