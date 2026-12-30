package studio.script.compiler.check

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.compiler.bind.EndingBook
import studio.script.compiler.bind.endings
import studio.script.compiler.lower.Written
import studio.script.compiler.report.flags
import studio.script.compiler.report.flagsShown
import studio.script.model.story.EndingTable
import studio.script.model.story.Sittings
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import studio.script.model.story.SuspectBook
import studio.script.model.story.ThreadBook
import studio.script.model.story.WatchBook

/** Something beside the script that asks for flags, or for his answer itself, and shows him what came of it. */
internal class FlagReader(
    /** What it does, as the writer reads it behind the flag. */
    val does: String,
    val flags: Set<FlagId>,
    val answers: Set<EndingTable.Settled> = emptySet(),
    /** Null when it speaks as soon as the flag is there. */
    val from: Fact.Passed? = null,
    /** It speaks once, there, and not from there on. */
    val once: Boolean = false,
)

/**
 * Everything beside the script that reads a flag. The tables that speak only from some line on are named here. Any other
 * one speaks at once, so a new table that nobody has thought of is refused too, and gives nothing away.
 */
internal fun SeasonInput.flagReaders(): List<FlagReader> {
    val phone = source.manifest.phone
    val shown = (phone.indicators + phone.widgets).flatMap(::flagsShown).toSet()
    return listOf(FlagReader("changes the phone in title.toml", shown)) + promises() + devices() + hearings() +
        listOfNotNull(end()) + others()
}

/** A promise without words is for the writer alone. */
private fun SeasonInput.promises(): List<FlagReader> =
    books
        .of(ThreadBook.TABLE)
        ?.value
        ?.thread
        .orEmpty()
        .filter { it.words != null }
        .flatMap { it.kept + it.made }
        .map { FlagReader("opens or keeps a promise", it.flags?.flags.orEmpty()) }

/** The page of his devices has a row from its first line on. */
private fun SeasonInput.devices(): List<FlagReader> {
    val book = books.of(WatchBook.TABLE)?.value ?: return emptyList()

    fun row(
        given: FlagExpr?,
        from: StoryLine?,
    ) = FlagReader("changes the page of his devices", given?.flags.orEmpty(), from = from?.let(::here))
        .takeUnless { from != null && comesLater(from) }

    return book.watch.mapNotNull { row(it.given, it.from) } + book.device.mapNotNull { row(it.given, it.from) }
}

/** The outcome of a hearing is chosen when it closes, and it never turns. */
private fun SeasonInput.hearings(): List<FlagReader> =
    episodes.flatMap { episode ->
        episode.tables
            .of(Sittings.TABLE)
            ?.value
            .orEmpty()
            .map { (id, sitting) ->
                val flags = sitting.degrees.flatMap { it.whenever?.flags.orEmpty() }.toSet()
                FlagReader("chooses the outcome of the hearing \"$id\"", flags, from = here(sitting.until), once = true)
            }
    }

/** Which end he has is read when the last evening closes. */
private fun SeasonInput.end(): FlagReader? {
    val table = endings()?.getOrNull() ?: return null
    val last = episodes.map { it.pack }.first { it.header.episode == table.after }
    val from = Fact.Passed(table.after, last.ops.lastIndex)
    return FlagReader("decides which end he has", table.flags, table.chose, from, once = true)
}

private fun SeasonInput.others(): List<FlagReader> =
    (episodes.map { it.tables } + books)
        .flatMap { it.written.entries }
        .filterNot { (table, _) -> table in placed }
        .map { (table, written) -> FlagReader("changes what ${written.file()} says", table.flags(written.value)) }

private fun Written<*>.file() = at("").file

private fun SeasonInput.here(line: StoryLine) =
    Fact.Passed(line.episode, line.pc).takeIf { line.season == tree.season.id }

private fun SeasonInput.comesLater(line: StoryLine): Boolean {
    val seasons = source.manifest.seasons.map { it.id }
    return seasons.indexOf(line.season) > seasons.indexOf(tree.season.id)
}

/** Whom he can name at night has become a question of the script, and there it is found. */
private val placed: Set<StoryTable<*>> =
    setOf(ThreadBook.TABLE, WatchBook.TABLE, Sittings.TABLE, SuspectBook.TABLE, EndingBook.TABLE)
