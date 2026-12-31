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
    private var written = emptyMap<Int, List<*>>()

    /** The wall at this [question]. The clocks he has set at an earlier one stay set. */
    internal fun wall(
        wall: WallClock,
        question: Int,
    ): WallState =
        walls.getOrPut(question) {
            val earlier = walls.values.lastOrNull { it.wall.id == wall.wall.id }
            val before = written.values.lastOrNull { earlier == null && it.isAbout(wall.wall) }
            WallState(wall, earlier).also { state ->
                val here = written[question]?.takeIf { it.isAbout(wall.wall) }
                (here ?: before)?.let(state::setClocks)
                here?.let(state::standAs)
            }
        }

    /** All of it in values that Android can write down. */
    internal fun save(): List<Any?> {
        val laid = written + walls.mapValues { (_, wall) -> wall.save() }
        return listOf(list.chosen, open?.thread?.value, open?.seq, places.save(), laid)
    }

    /** Null as long as he has touched nothing: most evenings have no film, and nothing is written for them. */
    internal fun saved(): List<Any?>? = save().takeIf { it != untouched }

    /** What save() wrote, perhaps in an older build of the app: what has another shape by now is laid aside. */
    internal fun load(saved: List<*>) {
        list.chosen = saved.at(CHOSEN)
        open = saved.message(OPEN)
        places.load(saved.at<List<*>>(FILMS).orEmpty())
        val laid = saved.at<Map<*, *>>(WALLS).orEmpty()
        written = laid.keys.filterIsInstance<Int>().associateWith { (laid[it] as? List<*>).orEmpty() }
    }

    private companion object {
        val untouched = FilmMemory().save()
        const val CHOSEN = 0
        const val OPEN = 1
        const val FILMS = 3
        const val WALLS = 4
    }
}

/** What stands at this [place], if it still is what it was. An app that is newer than the evening reads it too. */
internal inline fun <reified T> List<*>.at(place: Int): T? = getOrNull(place) as? T

/** A conversation at [place] and the message in it. */
internal fun List<*>.message(place: Int): OpenFilm? {
    val thread = at<String>(place) ?: return null
    return at<Int>(place.inc())?.let { OpenFilm(ThreadId(thread), it) }
}
