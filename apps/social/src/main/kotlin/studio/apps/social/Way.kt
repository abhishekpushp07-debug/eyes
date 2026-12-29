package studio.apps.social

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue

private const val LAST = 1
private const val SEPARATOR = ':'

/** What lies over the feed. The name goes into the saved state of the phone. */
internal enum class Kind { POST, PERSON, STORY }

/** [id] is that of the post, of the person, or of the story he opened first. */
@Immutable
internal data class Place(
    val kind: Kind,
    val id: String,
) {
    val key: String get() = kind.name + SEPARATOR + id

    companion object {
        fun of(key: String) = Place(Kind.valueOf(key.substringBefore(SEPARATOR)), key.substringAfter(SEPARATOR))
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
        places = places.takeWhile { it != place } + place
    }

    fun back() {
        places = places.dropLast(LAST)
    }

    companion object {
        val Keeper: Saver<Way, Any> =
            listSaver(save = { way -> way.places.map(Place::key) }, restore = { Way(it.map(Place::of)) })
    }
}
