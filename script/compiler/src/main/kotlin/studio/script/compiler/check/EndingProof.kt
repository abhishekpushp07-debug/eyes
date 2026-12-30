package studio.script.compiler.check

import studio.kernel.EndingId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.script.compiler.bind.EndingBook
import studio.script.compiler.bind.endings
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.player
import studio.script.model.story.EndingTable
import studio.script.model.story.EndingTable.Ending

private const val ONE = 1

/** What is wrong with the [id] of an ending. [at] is its place in the writer's file, [message] is for him alone. */
internal data class EndingFault(
    val what: What,
    val id: String,
    val at: String,
    val message: String,
) {
    enum class What { NO_ROAD, HOLE, OVERLAP, TOO_MANY }
}

/**
 * Walks every road of the season to its last lock and asks the table which end is there: one, on each of them. [seen] is
 * how many different things can be true then, as far as the table reads them, and [roads] how many of these lead to an end.
 */
internal class EndingProof(
    val seen: Int,
    val roads: Map<EndingId, Int>,
    val faults: List<EndingFault>,
) {
    companion object {
        fun of(
            input: SeasonInput,
            table: EndingTable,
            limit: Int = Roads.MAX_STATES,
        ): EndingProof {
            val season = input.episodes.map { it.pack }.filter { it.header.episode <= table.after }
            return when (val roads = Roads.of(season, table.watched(), input.source.player, limit)) {
                is Outcome.Ok -> Ends(table, roads.value.end, RoadWords(input.episodes)).proof()
                is Outcome.Err -> EndingProof(ONE.dec(), emptyMap(), roads.problems.map { unproven(it.message) })
            }
        }

        private fun unproven(why: String): EndingFault {
            val advice = "Let fewer flags and answers decide how it ends"
            return EndingFault(EndingFault.What.TOO_MANY, "endings", "ending", "$why $advice")
        }
    }
}

private class Ends(
    private val table: EndingTable,
    roads: List<Road>,
    private val words: RoadWords,
) {
    private val met = roads.map { it to table.matching(it.flags(), it.settled()) }

    fun proof(): EndingProof {
        val roads = table.endings.associate { ending -> ending.id to met.count { (_, ends) -> ending in ends } }
        return EndingProof(met.size, roads, unreached() + listOfNotNull(hole()) + overlaps())
    }

    private fun unreached(): List<EndingFault> =
        table.endings
            .filter { ending -> met.none { (_, ends) -> ending in ends } }
            .map { EndingFault(EndingFault.What.NO_ROAD, it.id.value, it.at(), "No road leads to \"${it.name}\"") }

    private fun hole(): EndingFault? {
        val open = met.filter { (_, ends) -> ends.isEmpty() }.map { (road, _) -> road }
        if (open.isEmpty()) return null
        val many = if (open.size == ONE) "One kind of road ends" else "${open.size} kinds of road end"
        return EndingFault(EndingFault.What.HOLE, "endings", "ending", "$many nowhere.${words.shortest(open)}")
    }

    /** One fault for every two endings that meet, however many roads they share. */
    private fun overlaps(): List<EndingFault> =
        met
            .flatMap { (road, ends) -> ends.pairs().map { it to road } }
            .groupBy({ (pair, _) -> pair }, { (_, road) -> road })
            .map { (pair, roads) ->
                val (one, other) = pair
                val message = "\"${one.name}\" and \"${other.name}\" both take a road.${words.shortest(roads)}"
                EndingFault(EndingFault.What.OVERLAP, "${one.id}/${other.id}", other.at(), message)
            }

    private fun List<Ending>.pairs() = flatMapIndexed { index, one -> drop(index.inc()).map { one to it } }

    private fun Ending.at() = "ending[${table.endings.indexOf(this)}].when"
}

private fun RoadWords.shortest(roads: List<Road>) = example(roads.minBy { it.turns.size })

/** All that decides how it ends. */
internal fun EndingTable.watched(): List<Fact> = flags.map(Fact::Flagged) + chose.map(Fact::Chose)

internal fun Road.flags() = facts.filterIsInstance<Fact.Flagged>().map { it.flag }.toSet()

internal fun Road.settled() = facts.filterIsInstance<Fact.Chose>().map { it.answer }.toSet()

/** What the writer has to mend in `book/endings.toml`, first in the rows, then in what they come to and what stands there. */
internal fun endingProblems(input: SeasonInput): List<Problem> {
    val read = input.endings() ?: return emptyList()
    val table = read.getOrNull() ?: return read.problemsOrEmpty()
    val book = checkNotNull(input.books.of(EndingBook.TABLE))
    val faults = EndingProof.of(input, table).faults
    val unproven = faults.any { it.what == EndingFault.What.TOO_MANY }
    return faults.map { invalid(book.at(it.at), it.message) } +
        if (unproven) emptyList() else lastSceneProblems(input, table)
}
