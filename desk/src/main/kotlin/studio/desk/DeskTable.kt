package studio.desk

import studio.script.compiler.assets.clockOf
import studio.script.compiler.bind.Region
import studio.script.compiler.bind.Shelf
import studio.sim.DeskBook
import studio.sim.DeskRow
import studio.sim.DeskTalk
import java.nio.file.Files
import java.nio.file.Path

private const val PICTURE = "image/webp"
private const val CLIP = "video/mp4"

/** Only its own size is played on the desk. */
private const val LARGE = ".large.mp4"
private val types = mapOf("image" to PICTURE, "clip" to CLIP)

/** A file of the title that the page may show. */
internal data class Medium(
    val path: Path,
    val type: String,
)

/** What lies on the table for a hand to point at, in the title as the desk compiled it last. */
internal class DeskTable(
    private val book: DeskBook,
) {
    val media: Map<String, Medium> =
        book.media
            .filter { it.kind in types && !it.path.endsWith(LARGE) }
            .associate { it.id to Medium(book.folder.resolve(it.path), types.getValue(it.kind)) }
    private val films =
        media.filterValues { it.type == CLIP }.map { (id, clip) ->
            val clock = clockOf(Files.readAllBytes(clip.path))
            Film(id, clock?.frames, clock?.fps)
        }

    /** The binding file may name any frame of any clip, for a script is often ahead of its films. A hand can only stop one that is here. */
    fun refusal(on: Thing): String? {
        if (on !is OnFilm) return null
        val film = films.find { it.id == on.clip } ?: return "This title has no such clip"
        val frames = film.frames ?: return "This clip has no steady number of frames in a second"
        return "This clip has $frames frames".takeIf { maxOf(on.from, on.to) >= frames }
    }

    /** The binding file reads [text], and [drawn] is how it would read after a yes. */
    fun view(
        text: String,
        drawn: String,
    ): Table {
        val known = shelf(text)?.pictures.orEmpty().flatMap { it.places }
        val shelf = shelf(drawn)
        return Table(
            book.run.talks.map { it.view("") },
            shelf?.pictures.orEmpty().map { picture ->
                val spots = picture.places.map { it.spot(fresh = it !in known) }
                Picture(picture.id, picture.alt, spots, media[picture.id]?.type == PICTURE)
            },
            films,
            shelf?.papers.orEmpty().map { Paper(it.id.value, it.name, it.lines) },
        )
    }

    private fun shelf(text: String): Shelf? = book.hand.shelf(text).getOrNull()

    private fun Region.spot(fresh: Boolean) = Spot(altLabel ?: id, shape, coords, fresh)
}

internal fun DeskTalk.view(question: String): Talk = Talk(place, rows.map(DeskRow::view), question, OPENING)

private fun DeskRow.view() = Row(side, text, name, time, line)

/** The turn before the first hand. Every later one the robot counts. */
private const val OPENING = 0
