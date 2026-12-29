package studio.surfaces.hearing

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import studio.kernel.Lexicon
import studio.script.model.story.Sitting.Side

/** Somebody in the room. [floor] is whose turn it is: that person stands. [speaks] is who spoke last: the light is on that seat. */
@Immutable
internal data class RoomSeat(
    val id: String,
    val name: String,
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
            .joinToString("") { lexicon.text(PRESIDES, "who" to it.name) + " " } + now(lexicon)

    /** What is left of the room when it is folded away. */
    fun now(lexicon: Lexicon): String =
        listOfNotNull(
            seats.firstOrNull { it.speaks }?.let { lexicon.text(SPEAKS, "who" to it.name) },
            seats.firstOrNull { it.floor }?.let {
                if (it.side == Side.OURS) lexicon.text(YOURS) else lexicon.text(TURN, "who" to it.name)
            },
        ).joinToString(" ")

    private fun spot(seat: RoomSeat): Spot =
        when {
            across -> if (seat.side == Side.OURS) Spot.NEAR_CHAIR else Spot.FAR_CHAIR
            seat.side == Side.BENCH -> Spot.BENCH
            seat.side == Side.OURS -> Spot.OURS
            seat.side == Side.THEIRS -> Spot.THEIRS
            else -> Spot.WITNESS
        }
}

/** Middle of a head, across and down, as parts of the strip. [room] is what its names may take of the width. */
internal enum class Spot(
    val x: Float,
    val y: Float,
    val size: Float,
    val room: Float,
) {
    BENCH(MIDDLE_X, BENCH_Y, SMALL, WIDE),
    THEIRS(LEFT_X, SIDE_Y, FULL, WIDE),
    WITNESS(RIGHT_X, SIDE_Y, FULL, WIDE),
    OURS(MIDDLE_X, OURS_Y, FULL, WIDE),
    NEAR_CHAIR(CHAIR_X, CHAIR_Y, LARGE, HALF),
    FAR_CHAIR(FULL - CHAIR_X, CHAIR_Y, LARGE, HALF),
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
private const val HALF = 0.5f
private const val MIDDLE_X = 0.5f
private const val LEFT_X = 0.17f
private const val RIGHT_X = 0.83f
private const val CHAIR_X = 0.2f
private const val WIDE = 0.32f
private const val BENCH_Y = 0.15f
private const val SIDE_Y = 0.44f
private const val OURS_Y = 0.65f
private const val CHAIR_Y = 0.42f
private const val SMALL = 0.7f
private const val FULL = 1f
private const val LARGE = 1.2f
