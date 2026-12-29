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

    data class Album(
        val id: String,
    ) : Place {
        override val parent = Albums
    }
}

/** Where the player stands in the app. It lives as long as the playback, so that he returns to the picture he left. */
internal data class Visit(
    val place: Place = Place.Newest,
    val open: String? = null,
    private val spots: PersistentMap<Place, Spot> = persistentMapOf(),
) {
    val spot: Spot? get() = spots[place]

    /** Null: there is nothing left to close, the phone takes over. */
    fun back(): Visit? = if (open != null) copy(open = null) else place.parent?.let(::go)

    fun go(to: Place): Visit = copy(place = to, open = null)

    fun look(picture: String?): Visit = copy(open = picture)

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
        return if (open == null || rows.page(open) != null) this else copy(open = null)
    }
}
