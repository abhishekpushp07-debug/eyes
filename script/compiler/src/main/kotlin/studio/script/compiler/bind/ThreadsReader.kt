package studio.script.compiler.bind

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.check.MadeTables
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.words
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.Mark
import studio.script.model.story.Moment
import studio.script.model.story.ThreadBook
import studio.script.model.story.Threads

/** A moment of this season as a pack keeps it, and the first [episode] that may know of it. */
internal class Placed(
    val episode: Int,
    val mark: Mark,
)

/** Null for a moment of another season. */
internal fun SeasonInput.placed(moment: Moment): Placed? {
    val line = moment.line
    if (line != null) {
        return Placed(line.episode, Mark.Reached(line.episode, line.pc)).takeIf { line.season == tree.season.id }
    }
    val flags = checkNotNull(moment.flags)
    return since(flags)?.let { Placed(it, Mark.Holds(flags)) }
}

/** The first episode by which every flag it wants can be set. */
private fun SeasonInput.since(flags: FlagExpr): Int? {
    val wanted = flags.terms.filterNot { it.negated }.map { it.flag }
    val first = wanted.map { flag -> packs().firstOrNull { it.sets(flag) } ?: return null }
    return (first + packs().first()).maxOf { it.header.episode }
}

private fun SeasonInput.packs() = episodes.map { it.pack }

private fun EpisodePack.sets(flag: FlagId): Boolean = interactions.any { ask -> ask.options.any { flag in it.flags } }

/** Each episode gets the promises that are made in it, and of all others only where it keeps them. */
internal fun makeThreads(
    input: SeasonInput,
    into: MadeTables,
) {
    val rows =
        input.books
            .of(ThreadBook.TABLE)
            ?.value
            ?.thread
            .orEmpty()
            .filter { it.words != null }
    for (episode in input.packs().map { it.header.episode }) {
        val here = rows.mapNotNull { input.part(it, episode) }
        if (here.isNotEmpty()) into.put(episode, Threads.TABLE, Threads(here))
    }
}

private fun SeasonInput.part(
    row: ThreadBook.Row,
    episode: Int,
): Threads.Promise? {
    val opens = marks(listOf(row.made), episode)
    val closes = marks(row.kept, episode)
    if (opens.isEmpty() && closes.isEmpty()) return null
    return Threads.Promise(row.id, row.words.takeIf { opens.isNotEmpty() }, opens, closes)
}

private fun SeasonInput.marks(
    moments: List<Moment>,
    episode: Int,
): List<Mark> = moments.mapNotNull(::placed).filter { it.episode == episode }.map { it.mark }

/** What he is shown of a promise has to be what somebody said when it was made. */
internal fun threadProblems(input: SeasonInput): List<Problem> {
    val book = input.books.of(ThreadBook.TABLE) ?: return emptyList()
    return book.value.thread.mapIndexedNotNull { index, row ->
        val words = row.words ?: return@mapIndexedNotNull null
        val made = input.placed(row.made)?.episode ?: return@mapIndexedNotNull null
        val lines = input.packs().first { it.header.episode == made }.lines()
        if (words.isNotBlank() && lines.any { it.includesQuote(words) }) return@mapIndexedNotNull null
        val text = "Nobody says this in episode $made, where the promise is made. Quote the script word for word."
        invalid(book.at("thread[$index].words"), text, ProblemCode.BIND_CLAIM_NOT_IN_SCRIPT)
    }
}

/** Everything that is said in the episode, and what he may say himself. */
private fun EpisodePack.lines(): List<String> {
    val options = interactions.flatMap { it.options }
    val said = (ops + options.flatMap { it.outcome }).filterIsInstance<Op.Say>().map { it.body.words() }
    return said + options.map { it.label }
}
