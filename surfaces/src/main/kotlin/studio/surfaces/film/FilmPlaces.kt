package studio.surfaces.film

import androidx.compose.ui.geometry.Offset
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.ui.phone.plugin.OpenFilm

/** Where he left a film, and what he had marked in it. */
internal data class FilmPlace(
    val frame: Int = START,
    val zoom: FilmZoom = FilmZoom(),
    val marks: FilmMarks = FilmMarks(),
    /** Only while it is open: another player under his hands goes on, and nothing that was closed begins by itself. */
    val runs: Boolean = false,
)

/** Whose place it is: the message that brought the film. None while only a question has shown it to him. */
internal data class FilmSpot(
    val film: AssetId,
    val message: OpenFilm? = null,
)

/**
 * What he left behind in every film, message by message: the same film sent twice is two moments of his evening. It
 * outlives the pages, and one that is open is asked where it stands now: a phone that is ended closes no page, and a
 * player that fails hands over in the middle.
 */
internal class FilmPlaces {
    private val left = mutableMapOf<FilmSpot, FilmPlace>()
    private val open = mutableMapOf<FilmSpot, FilmPageState>()

    /** The newest stands last. */
    private val all get() = left - open.keys + open.mapValues { (_, page) -> page.place }

    /** A question goes on with the message in which he saw its film last, and what he does there he has done to that one. */
    fun spotOf(
        film: AssetId,
        message: OpenFilm? = null,
    ): FilmSpot = message?.let { FilmSpot(film, it) } ?: last(film)?.key ?: FilmSpot(film)

    /** The first message he opens goes on where a question left its film. What he has marked goes with him everywhere. */
    operator fun get(spot: FilmSpot): FilmPlace {
        val place = all[spot] ?: all[FilmSpot(spot.film)] ?: FilmPlace()
        return place.copy(marks = last(spot.film)?.value?.marks ?: place.marks)
    }

    private fun last(film: AssetId) = all.entries.lastOrNull { it.key.film == film }

    fun open(
        page: FilmPageState,
        spot: FilmSpot = spotOf(page.film.id),
    ) {
        if (spot.message != null) left.remove(FilmSpot(spot.film))
        open[spot] = page
    }

    /** The page that lies over this one may have the same film already. */
    fun close(
        page: FilmPageState,
        spot: FilmSpot = spotOf(page.film.id),
    ) {
        leave(spot, page.place.copy(runs = false))
        if (open[spot] === page) open.remove(spot)
    }

    private fun leave(
        spot: FilmSpot,
        place: FilmPlace,
    ) {
        left.remove(spot)
        left[spot] = place
    }

    fun save(): List<List<Any?>> = all.map { (spot, place) -> place.saved(spot) }

    fun load(saved: List<List<Any?>>) {
        for (place in saved) leave(place.spot(), place.place())
    }
}

internal fun FilmPlace.saved(spot: FilmSpot): List<Any?> =
    listOf(
        spot.film.value,
        spot.message?.thread?.value,
        spot.message?.seq,
        frame,
        zoom.scale,
        zoom.middle.x,
        zoom.middle.y,
        marks.question,
        marks.from,
        marks.to,
        marks.thing,
        marks.film?.value,
    )

/** Of what [saved] wrote. */
internal fun List<Any?>.spot(): FilmSpot {
    val (film, thread, seq) = this
    return FilmSpot(AssetId(film as String), (thread as String?)?.let { OpenFilm(ThreadId(it), seq as Int) })
}

internal fun List<Any?>.place(): FilmPlace {
    val (frame, scale, x, y) = drop(SPOT)
    val (question, from, to, thing, film) = takeLast(MARKS)
    val zoom = FilmZoom(scale as Float, Offset(x as Float, y as Float))
    val marks =
        FilmMarks(question as Int, from as Int?, to as Int?, thing as String?, (film as String?)?.let(::AssetId))
    return FilmPlace(frame as Int, zoom, marks)
}

private const val START = 0
private const val SPOT = 3
private const val MARKS = 5
