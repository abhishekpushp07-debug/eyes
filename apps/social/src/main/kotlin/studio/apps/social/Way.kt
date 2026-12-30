package studio.apps.social

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue

private const val LAST = 1
private const val PARTS = 3
private const val SEPARATOR = ":"

/** What lies over the feed. The name goes into the saved state of the phone. */
internal enum class Kind { POST, PERSON, STORY, REEL, SEARCH }

/** [id] is that of the post, of the person, or of the story or reel he opened first. [frame] is the picture of a reel that a link leads to. */
@Immutable
internal data class Place(
    val kind: Kind,
    val id: String,
    val frame: Int? = null,
) {
    val key: String get() = listOf(kind.name, frame?.toString().orEmpty(), id).joinToString(SEPARATOR)

    companion object {
        fun of(key: String): Place {
            val (kind, frame, id) = key.split(SEPARATOR, limit = PARTS)
            return Place(Kind.valueOf(kind), id, frame.toIntOrNull())
        }
    }
}

/** The way from the feed to where he is. Who comes to a place a second time is back there, so the way has no circles. */
@Stable
internal class Way(
    start: List<Place> = emptyList(),
) {
    private var places by mutableStateOf(start)
    val here: Place? get() = places.lastOrNull()

    fun go(place: Place) {
        places = places.takeWhile { it.kind != place.kind || it.id != place.id } + place
    }

    /** Goes on to [next]. Back from there he finds [here] and not what this place was when he came. */
    fun go(
        next: Place,
        here: Place,
    ) {
        places = places.dropLast(LAST) + here
        go(next)
    }

    fun back() {
        places = places.dropLast(LAST)
    }

    companion object {
        val Keeper: Saver<Way, Any> =
            listSaver(save = { way -> way.places.map(Place::key) }, restore = { Way(it.map(Place::of)) })
    }
}
