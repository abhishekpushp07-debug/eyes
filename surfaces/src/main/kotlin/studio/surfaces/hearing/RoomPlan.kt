package studio.surfaces.hearing

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import studio.kernel.Lexicon
import studio.script.model.story.Sitting.Side

/** Somebody in the room. Without a [name] he does not know yet who that is, and the seat says so by saying nothing. [floor] is whose turn it is: that person stands. [speaks] is who spoke last: the light is on that seat. */
@Immutable
internal data class RoomSeat(
    val id: String,
    val name: String?,
    val side: Side,
    val floor: Boolean = false,
    val speaks: Boolean = false,
)

/** Who sits where, seen from where he stands. [across] is one table with two chairs, otherwise it is a room with a bench. */
@Immutable
internal data class RoomPlan(
    val seats: PersistentList<RoomSeat>,
    val across: Boolean = false,
) {
    val places: List<Place> =
        seats.map { seat ->
            val row = seats.filter { spot(it) == spot(seat) }
            val spot = spot(seat)
            val step = spot.room / row.size
            Place(spot.x + (row.indexOf(seat) - row.lastIndex * HALF) * step, spot, step)
        }

    /** The whole room in one breath: who presides, who speaks, whose turn it is. */
    fun spoken(lexicon: Lexicon): String =
        seats
            .filter { it.side == Side.BENCH }
            .mapNotNull { it.name }
            .joinToString("") { lexicon.text(PRESIDES, "who" to it) + " " } + now(lexicon)

    /** What is left of the room when it is folded away. */
    fun now(lexicon: Lexicon): String =
        listOfNotNull(
            seats.firstOrNull { it.speaks }?.let { lexicon.about(SPEAKS, it.name) },
            seats.firstOrNull { it.floor }?.let {
                if (it.side ==
                    Side.OURS
                ) {
                    lexicon.text(YOURS)
                } else {
                    lexicon.about(TURN, it.name)
                }
            },
        ).joinToString(" ")

    private fun Lexicon.about(
        what: String,
        name: String?,
    ): String = if (name == null) text(what + UNNAMED) else text(what, "who" to name)

    private fun spot(seat: RoomSeat): Spot =
        when {
            across -> if (seat.side == Side.OURS) Spot.NEAR_CHAIR else Spot.FAR_CHAIR
            seat.side == Side.BENCH -> Spot.BENCH
            seat.side == Side.OURS -> Spot.OURS
            seat.side == Side.THEIRS -> Spot.THEIRS
            else -> Spot.WITNESS
        }
}

/**
 * Middle of a head, across and down, and its height, as parts of the strip. [room] is what its names may take of the width,
 * and [lamp] is where the light above that seat comes to rest.
 */
internal enum class Spot(
    val x: Float,
    val y: Float,
    val size: Float,
    val room: Float,
    val lamp: Float,
) {
    BENCH(MIDDLE_X, BENCH_Y, BENCH_HEAD, WIDE, BENCH_LAMP),
    THEIRS(LEFT_X, SIDE_Y, SIDE_HEAD, WIDE, SIDE_LAMP),
    WITNESS(RIGHT_X, SIDE_Y, SIDE_HEAD, WIDE, SIDE_LAMP),
    OURS(MIDDLE_X, OURS_Y, OURS_HEAD, WIDE, OURS_LAMP),
    NEAR_CHAIR(CHAIR_X, CHAIR_Y, CHAIR_HEAD, HALF, SIDE_LAMP),
    FAR_CHAIR(WHOLE - CHAIR_X, CHAIR_Y, CHAIR_HEAD, HALF, SIDE_LAMP),
}

/** One person's place in the strip. */
internal class Place(
    val x: Float,
    val spot: Spot,
    val width: Float,
)

private const val PRESIDES = "hearing.room.presides"
private const val SPEAKS = "hearing.room.speaks"
private const val TURN = "hearing.room.turn"
private const val YOURS = "hearing.room.yours"

/** The same sentence about somebody whose name he does not know. */
private const val UNNAMED = ".unnamed"
private const val HALF = 0.5f
private const val MIDDLE_X = 0.5f
private const val LEFT_X = 0.17f
private const val RIGHT_X = 0.83f
private const val CHAIR_X = 0.24f
private const val WIDE = 0.32f
private const val WHOLE = 1f
private const val BENCH_Y = 0.16f
private const val BENCH_HEAD = 0.14f
private const val BENCH_LAMP = 0.33f
private const val SIDE_Y = 0.42f
private const val SIDE_HEAD = 0.19f
private const val SIDE_LAMP = 0.68f
private const val OURS_Y = 0.72f
private const val OURS_HEAD = 0.25f
private const val OURS_LAMP = 0.86f
private const val CHAIR_Y = 0.36f
private const val CHAIR_HEAD = 0.21f
