package studio.apps.photos

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentMap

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

private val shelves = listOf(Place.Newest, Place.Albums, Place.Bin)
private const val FIRST = 0

/** So many names has a place, what lies open, and a row of the grid. */
private const val PLACE = 2
private const val OPEN = 2
private const val SPOT = 3

/** What lies open: which of its frames when it is a burst, and whether it runs when it is a film. */
internal data class Open(
    val picture: String,
    val frame: Int = FIRST,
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

    /** Where he stands on each page, to be written down: no picture and no word, and a film does not run on by itself. */
    fun names(): List<Any?> =
        place.names() + listOf(open?.picture, open?.frame) +
            spots.flatMap { (at, spot) -> at.names() + listOf(spot.key, spot.offset, spot.index) }

    fun found(names: List<Any?>): Visit {
        val (picture, frame) = names.drop(PLACE)
        val rows =
            names.drop(PLACE + OPEN).chunked(PLACE + SPOT).associate {
                val (key, offset, index) = it.drop(PLACE)
                placed(it) to Spot(key as String, offset as Int, index as Int)
            }
        val at = (picture as? String)?.let { Open(it, frame as Int) }
        return copy(place = placed(names), open = at, spots = rows.toPersistentMap())
    }

    private fun Place.names() = listOf(shelves.indexOf(this), (this as? Place.Album)?.id)

    private fun placed(names: List<Any?>): Place {
        val (shelf, album) = names
        return (album as? String)?.let(Place::Album) ?: shelves[shelf as Int]
    }

    /** An album or a picture can be gone by the time the player returns. */
    fun within(
        albums: Set<String>,
        rows: PhotoRows,
    ): Visit {
        val here = place
        if (here is Place.Album && here.id !in albums) return go(Place.Albums)
        val shown = open?.let { rows.page(it.picture) }?.let(rows.pictures::get)
        return when {
            open == null || (shown != null && open.frame in shown.held.frames.indices) -> this

            // A burst can have fewer pictures than when he left.
            else -> copy(open = shown?.let { open.copy(frame = FIRST) })
        }
    }
}
