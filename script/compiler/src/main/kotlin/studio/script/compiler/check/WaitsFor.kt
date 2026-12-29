package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.lower.Written
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.EpisodeNeeds
import studio.script.compiler.report.NeedState
import studio.script.compiler.report.PlacedNeed
import studio.script.compiler.report.title
import studio.script.model.nearestKey
import studio.script.model.story.NeedBook
import studio.script.model.story.NeedBook.Met

/**
 * What `book/needs.toml` says against what the story asks for. A thing nobody has built plays as plain text and costs the
 * writer nothing, with a row or without. So nothing here is worse than a warning, and only a release names what still waits.
 */
internal class WaitsFor(
    private val source: TitleSource,
    private val seasons: List<CheckedSeason>,
) {
    /** One thing the story asks for, and the rows that speak of it. A row for its line comes before one for the whole story. */
    private class Asked(
        val placed: PlacedNeed,
        val rows: List<Int>,
    )

    // While a season cannot be read whole, a row for it would look as if it spoke of nothing.
    private val book: Written<NeedBook>? =
        seasons.map { it.books.of(NeedBook.TABLE) }.takeIf { null !in it }?.firstOrNull()
    private val rows = book?.value?.need.orEmpty()

    fun problems(release: Boolean): List<Problem> {
        if (rows.isEmpty() && !release) return emptyList()
        val asked = seasons.flatMap(::asked)
        val waits = if (release) asked.mapNotNull(::waiting) else emptyList()
        return rows.indices.mapNotNull { row -> fault(row, asked)?.let { warning(it, line(row)) } } + waits
    }

    private fun asked(season: CheckedSeason): List<Asked> =
        season.tree.episodes.flatMap { episode ->
            EpisodeNeeds(source, season.tree, episode).placed().map { placed ->
                val named = rows.indices.filter { rows[it].what.plain() == placed.need.title.plain() }
                val (whole, here) = named.partition { rows[it].at == null }
                Asked(placed, here.filter { season.lineOf(rows[it]) == placed.place.item }.ifEmpty { whole })
            }
        }

    /** The line of the script a row speaks of. Null for a row of another season. */
    private fun CheckedSeason.lineOf(row: NeedBook.Row): SourceRef? {
        val at = row.at ?: return null
        val pack = episodes.find { it.pack.header.season == at.season && it.pack.header.episode == at.episode }
        return pack?.sources?.refs?.getOrNull(at.pc)
    }

    /** The first thing that is wrong with a row, with what to write instead. */
    private fun fault(
        row: Int,
        asked: List<Asked>,
    ): String? {
        val mine = asked.filter { row in it.rows }
        val first = mine.minOfOrNull { it.rows.first() }
        val met = rows[row].met
        val bound = mine.firstNotNullOfOrNull { it.placed.place.binding }
        val open = mine.firstOrNull { it.placed.place.binding == null }?.placed
        return when {
            mine.isEmpty() -> {
                stray(row, asked)
            }

            first != row -> {
                "Line ${line(checkNotNull(first)).line} says already how this is met. Take one of the two out"
            }

            met == Met.BINDING && open != null -> {
                "Nothing says how it plays at ${open.place.item.told()}. Write its binding, or met = \"later\""
            }

            met != Met.BINDING && bound != null -> {
                "${bound.told()} says already how it plays. Take that out, or write met = \"binding\""
            }

            met == Met.LATER && mine.all { it.placed.need.state == NeedState.Ready } -> {
                "Its phase is here. Write its binding, or met = \"text\" if it stays plain text"
            }

            else -> {
                null
            }
        }
    }

    /** A row that speaks of nothing: the word is wrong, or the place is. */
    private fun stray(
        row: Int,
        asked: List<Asked>,
    ): String {
        val known = asked.map { it.placed.need.title }.distinct()
        val what = rows[row].what.plain()
        if (known.any { it.plain() == what }) {
            val whole = rows[row].at == null
            return if (whole) "Every place has a row of its own. Take this one out" else ELSEWHERE
        }
        val near = nearestKey(what, known)?.let { "Did you mean \"$it\"?" }
        return "The story asks for nothing of this name. ${near ?: "Copy the first column of the page of needs"}"
    }

    private fun waiting(asked: Asked): Problem? {
        val need = asked.placed.need
        val text = asked.rows.any { rows[it].met == Met.TEXT }
        if (text || need.state == NeedState.Ready) return null
        val phase =
            (need.state as? NeedState.Planned)?.let { "Phase ${it.phase} brings this" } ?: "Nobody builds this yet"
        val message = "$phase: ${need.title}. It plays as plain text. For good? Then met = \"text\" in book/needs.toml"
        return warning(message, need.ref)
    }

    private fun SourceRef.told() = "$file:$line"

    private fun line(row: Int): SourceRef = checkNotNull(book).at("need[$row]")

    private fun warning(
        message: String,
        ref: SourceRef,
    ) = Problem(ProblemCode.STORY_NEED_OPEN, Severity.WARNING, message, ref)

    private fun String.plain() = replace("`", "").trim().lowercase()

    private companion object {
        const val ELSEWHERE = "That line does not ask for it. Name another line, or leave out at"
    }
}
