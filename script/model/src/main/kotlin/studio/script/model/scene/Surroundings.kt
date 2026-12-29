package studio.script.model.scene

private const val QUARTER = 90
private const val HALF = 2
private const val OVERHEAD = 60
private const val LOW = 50

/** Seen from a stand, in the order in which one would say it: first what is ahead, then round to the right. */
public enum class Side { AHEAD, RIGHT, BEHIND, LEFT }

/** Up is well above the head, down is near the feet or under them. */
public enum class Level { UP, EVEN, DOWN }

/** [away] is in whole centimetres through the air. */
public data class Around(
    val id: String,
    val side: Side,
    val level: Level,
    val away: Int,
)

/**
 * What can be seen from [stand], for everybody who cannot see it: the nearest thing of every side comes first.
 * It holds only what the pictures of this stand really show. Something hidden stays hidden here too, because
 * "from where could it be seen" may be the question.
 */
public fun PlaceRef.around(stand: StandingPoint): List<Around> {
    val shown =
        listOfNotNull(
            stand.pictures?.still,
            stand.pictures?.round,
        ).flatMap { it.regions }.mapTo(mutableSetOf()) { it.id }
    val points = things.spots.associate { it.id to it.at } + things.tape.associate { it.id to it.at }
    return points
        .filterKeys { it in shown }
        .map { (id, at) -> Around(id, stand.sideOf(at), levelOf(stand.eye, at), distance(stand.eye, at)) }
        .sortedWith(compareBy(Around::side, Around::away, Around::id))
}

private fun StandingPoint.sideOf(point: RoomPoint): Side {
    val turn = (eye.at.directionTo(point.at) - facing + QUARTER / HALF).mod(FULL_TURN)
    return Side.entries[turn / QUARTER]
}

private fun PlaceRef.levelOf(
    eye: RoomPoint,
    point: RoomPoint,
): Level {
    val overEye = heightOf(point) - heightOf(eye)
    return when {
        overEye >= OVERHEAD -> Level.UP
        overEye + eye.up <= LOW -> Level.DOWN
        else -> Level.EVEN
    }
}
