package studio.surfaces.film

import androidx.compose.ui.geometry.Offset
import studio.kernel.AssetId
import studio.script.model.story.FilmDef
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

    fun load(saved: List<*>) {
        for (place in saved.filterIsInstance<List<*>>()) place.spot()?.let { leave(it, place.place()) }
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
internal fun List<*>.spot(): FilmSpot? = at<String>(FILM)?.let { FilmSpot(AssetId(it), message(MESSAGE)) }

/** Piece by piece: what makes no sense is as if he had never touched it. */
internal fun List<*>.place(): FilmPlace {
    val near = NEAR.mapNotNull { at<Float>(it)?.takeIf(Float::isFinite) }
    val zoom = if (near.size < NEAR.count()) FilmZoom() else near.let { (scale, x, y) -> FilmZoom(scale, Offset(x, y)) }
    val marks =
        at<Int>(QUESTION)?.let {
            val (from, to) = listOf(ENDS, ENDS.inc()).map { end -> at<Int>(end) }
            FilmMarks(it, from, to, at(THING), at<String>(THING.inc())?.let(::AssetId))
        }
    return FilmPlace(at(FRAME) ?: START, zoom, marks ?: FilmMarks())
}

/** The film of then may have been longer, and a window of then larger. */
internal fun FilmPlace.within(film: FilmDef): FilmPlace {
    val frames = START..film.size.frames.dec()
    val from = marks.from?.takeIf(frames::contains)
    val to = marks.to?.takeIf { it in frames && it >= (from ?: it) }
    return copy(frame = frame.coerceIn(frames), marks = marks.copy(from = from, to = to))
}

private const val START = 0
private const val FILM = 0
private const val MESSAGE = 1
private const val FRAME = 3
private val NEAR = 4..6
private const val QUESTION = 7
private const val ENDS = 8
private const val THING = 10
