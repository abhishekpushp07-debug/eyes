package studio.surfaces.film

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.kernel.ThreadId
import studio.script.model.story.WallClock
import studio.surfaces.wall.WallState
import studio.ui.phone.plugin.OpenFilm

/**
 * Where he left every film and every wall, for the question's page and for the conversation alike, whether he reads
 * them as lists, and the message whose film is open. [FilmPages.Kept] lets it outlive the phone. It knows no player.
 */
@Stable
public class FilmMemory {
    internal val places = FilmPlaces()
    internal val list = AsList()
    internal var open by mutableStateOf<OpenFilm?>(null)
    private val walls = mutableMapOf<Int, WallState>()

    /** The walls of the phone before this one, by question. A wall is built when somebody asks about it. */
    private var written = emptyMap<Int, List<Any?>>()

    /** The wall at this [question]. The clocks he has set at an earlier one stay set. */
    internal fun wall(
        wall: WallClock,
        question: Int,
    ): WallState =
        walls.getOrPut(question) {
            val earlier = walls.values.lastOrNull { it.wall.id == wall.wall.id }
            val before = written.values.lastOrNull { earlier == null && it.isAbout(wall.wall) }
            WallState(wall, earlier).also { state ->
                (written[question] ?: before)?.let(state::setClocks)
                written[question]?.let(state::standAs)
            }
        }

    /** All of it in values that Android can write down. */
    internal fun save(): List<Any?> {
        val laid = written + walls.mapValues { (_, wall) -> wall.save() }
        return listOf(list.chosen, open?.thread?.value, open?.seq, places.save(), laid)
    }

    @Suppress("UNCHECKED_CAST") // What save() wrote, and nobody else.
    internal fun load(saved: List<*>) {
        val (chosen, thread, seq, films, laid) = saved
        list.chosen = chosen as Boolean?
        open = (thread as String?)?.let { OpenFilm(ThreadId(it), seq as Int) }
        places.load(films as List<List<Any?>>)
        written = laid as Map<Int, List<Any?>>
    }
}
