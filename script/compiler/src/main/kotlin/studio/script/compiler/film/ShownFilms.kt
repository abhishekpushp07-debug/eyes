package studio.script.compiler.film

import studio.kernel.AssetId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.Op

private const val NOWHERE = -1

/** Where the player meets the films of an episode, and what somebody would miss who cannot see or hear them. */
internal class ShownFilms(
    private val episode: LoweredEpisode,
) {
    private val rows =
        episode.tables
            .of(FilmRows.TABLE)
            ?.value
            ?.film
            .orEmpty()

    /** By every file of a film: the film itself, its poster, its strip and its single stills. */
    private val byFile = rows.flatMap { row -> row.files().map { it.value to row } }.toMap()

    private fun FilmRow.files() = listOf(id, poster, strip.sheet) + seen.mapNotNull { it.still }

    val names: Set<String> = rows.mapTo(mutableSetOf()) { it.id.value }

    operator fun contains(file: String): Boolean = file in byFile

    /** Whether the phone can play it: only a film with a row has its frames, its poster and its strip. */
    fun has(film: String): Boolean = byFile[film]?.id?.value == film

    /** The opening film comes before the first line. */
    fun opens(file: String): Boolean = byFile[file]?.opening == true

    /** The first line of the script that shows the film, or hands over the wall it is on. Null when none does. */
    fun line(file: String): SourceRef? {
        val film = byFile[file]?.id
        val message = film?.let(::shows)
        val wall = episode.walls().firstOrNull { wall -> wall.files().any { it == film || it.value == file } }
        return episode.sources.refs.getOrNull(message ?: wall?.at?.pc ?: NOWHERE)
    }

    private fun shows(film: AssetId): Int? =
        episode.pack.ops
            .indexOfFirst { film in ((it as? Op.Say)?.body as? Body.Media)?.assets.orEmpty() }
            .takeUnless { it == NOWHERE }

    fun silent(
        film: String,
        sounds: Boolean,
    ): Boolean = rows.any { it.id.value == film && (it.seen.isEmpty() || (sounds && it.heard.isEmpty())) }
}
