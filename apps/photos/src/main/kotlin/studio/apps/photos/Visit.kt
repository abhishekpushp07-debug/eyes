package studio.apps.photos

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf

internal sealed interface Place {
    val parent: Place?

    data object Newest : Place {
        override val parent = null
    }

    data object Albums : Place {
        override val parent = Newest
    }

    /** What was thrown away. The way there leads through the albums, and nothing else points to it. */
    data object Bin : Place {
        override val parent = Albums
    }

    data class Album(
        val id: String,
    ) : Place {
        override val parent = Albums
    }
}

/** What lies open: which of its frames when it is a burst, and whether it runs when it is a film. */
internal data class Open(
    val picture: String,
    val frame: Int = 0,
    val running: Boolean = false,
)

/** Where the player stands in the app. It lives as long as the playback, so that he returns to the picture he left. */
internal data class Visit(
    val place: Place = Place.Newest,
    val open: Open? = null,
    private val spots: PersistentMap<Place, Spot> = persistentMapOf(),
) {
    val spot: Spot? get() = spots[place]

    /** Null: there is nothing left to close, the phone takes over. */
    fun back(): Visit? = if (open != null) copy(open = null) else place.parent?.let(::go)

    fun go(to: Place): Visit = copy(place = to, open = null)

    fun look(at: Open?): Visit = copy(open = at)

    /** Only what lies open can run, so there is never a second film, and none runs on behind a page that was left. */
    fun run(film: Boolean): Visit = copy(open = open?.copy(running = film))

    /** The grid says where it stood when it leaves the screen, which is after the player has gone on. */
    fun keep(
        at: Place,
        spot: Spot?,
    ): Visit = if (spot == null) this else copy(spots = spots.putting(at, spot))

    /** An album or a picture can be gone by the time the player returns. */
    fun within(
        albums: Set<String>,
        rows: PhotoRows,
    ): Visit {
        val here = place
        if (here is Place.Album && here.id !in albums) return go(Place.Albums)
        return if (open == null || rows.page(open.picture) != null) this else copy(open = null)
    }
}
