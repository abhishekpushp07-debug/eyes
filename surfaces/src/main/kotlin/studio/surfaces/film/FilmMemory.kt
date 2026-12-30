package studio.surfaces.film

import androidx.compose.runtime.Stable
import studio.script.model.story.WallClock
import studio.surfaces.wall.WallState

/**
 * Where he left every film and every wall, for the question's page and for the conversation alike, and whether he reads
 * them as lists. Whoever makes the [FilmPages] hands it in and says how long it lives. It knows no player.
 */
@Stable
public class FilmMemory {
    internal val places = FilmPlaces()
    internal val list = AsList()
    private val walls = mutableMapOf<Int, WallState>()

    /** The wall at this [question]. The clocks he has set at an earlier one stay set. */
    internal fun wall(
        wall: WallClock,
        question: Int,
    ): WallState {
        val earlier = walls.values.lastOrNull { it.wall.id == wall.wall.id }
        return walls.getOrPut(question) { WallState(wall, earlier) }
    }
}
