package studio.script.compiler.report

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.Placed
import studio.script.compiler.bind.placed
import studio.script.compiler.check.Fact
import studio.script.compiler.check.Road
import studio.script.compiler.check.RoadWords
import studio.script.compiler.check.Roads
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.failing
import studio.script.compiler.check.guard
import studio.script.compiler.lower.player
import studio.script.compiler.read.TitleSource
import studio.script.model.story.Mark
import studio.script.model.story.ThreadBook

/** What the story still owes, for the writer alone: one line for each promise, over every road he can take. */
public object OpenThreads {
    /** Null when the title has no book of promises. */
    public fun page(
        source: TitleSource,
        seasons: List<CheckedSeason>,
    ): String? {
        val rows = seasons.firstNotNullOfOrNull { it.books.of(ThreadBook.TABLE) }?.value?.thread ?: return null
        return buildString {
            appendLine("# What the story owes · ${source.manifest.name}")
            for (season in seasons) {
                appendLine()
                if (seasons.size >= TWO) appendLine("## ${season.tree.season.name}\n")
                val input = SeasonInput(source, season.tree, season.episodes, season.books)
                for (row in rows) input.placed(row.made)?.let { appendLine(ThreadLine(input, row, it).text()) }
            }
        }
    }
}

private class ThreadLine(
    private val input: SeasonInput,
    private val row: ThreadBook.Row,
    private val made: Placed,
) {
    private val packs = input.episodes.map { it.pack }
    private val words = RoadWords(input.episodes)
    private val kept = row.kept.mapNotNull(input::placed)

    fun text(): String {
        val alone = if (row.words == null) " · only for you" else ""
        val where = kept.joinToString(" or ") { it.said() }.ifEmpty { "nowhere" }
        return "- **${row.id}**$alone · made ${made.said()} · kept $where · ${found()}"
    }

    private fun found(): String {
        val watched = (kept + made).flatMap { it.watched() }.distinct()
        val roads =
            when (val all = Roads.of(packs, watched, input.source.player)) {
                is Outcome.Ok -> all.value
                is Outcome.Err -> return "there are too many roads to say where it stays open"
            }
        val promised = roads.end.filter { made.on(it) }
        if (promised.isEmpty()) return "never made on any road"
        return listOfNotNull(open(promised), twice(promised), tooEarly(roads)).joinToString(" · ")
    }

    private fun open(promised: List<Road>): String {
        val open = promised.filter { road -> kept.none { it.on(road) } }
        val shortest = open.shortest() ?: return "open nowhere"
        if (open.size == promised.size) return "open on every road"
        val names = open.map { road -> kept.map { it.missing(road) }.distinct().joinToString(" or ") }.distinct()
        return "open on the road ${names.joinToString(" and on ")}.${words.example(shortest)}"
    }

    private fun twice(promised: List<Road>): String? {
        val road = promised.filter { road -> kept.count { it.on(road) } >= TWO }.shortest() ?: return null
        return "kept twice, ${kept.filter { it.on(road) }.joinToString(" and ") { it.said() }}.${words.example(road)}"
    }

    /** The line that keeps it is read on a road on which nobody has promised anything yet. */
    private fun tooEarly(roads: Roads): String? {
        for (keeper in kept) {
            val line = keeper.place() ?: continue
            val road = roads.at(line).filterNot { made.on(it) }.shortest() ?: continue
            return "kept ${keeper.said()} before it was made.${words.example(road)}"
        }
        val line = made.place() ?: return null
        val early = kept.filter { it.place() == null }
        val road = roads.at(line).filter { road -> early.any { it.on(road) } }.shortest() ?: return null
        return "kept before it was made.${words.example(road)}"
    }

    private fun List<Road>.shortest(): Road? = minByOrNull { it.turns.size }

    private fun Placed.place(): Fact.Passed? = (mark as? Mark.Reached)?.let { Fact.Passed(it.episode, it.op) }

    /** What has to hold for it, the branch of a line or the flags themselves. */
    private fun Placed.condition(): FlagExpr? =
        when (val mark = mark) {
            is Mark.Reached -> packs.first { it.header.episode == mark.episode }.guard(mark.op)
            is Mark.Holds -> mark.flags
        }

    private fun Placed.watched(): List<Fact> = listOfNotNull(place()) + condition()?.flags.orEmpty().map(Fact::Flagged)

    private fun Placed.on(road: Road): Boolean =
        place()?.let { it in road.facts } ?: checkNotNull(condition()).holds(road.flags())

    private fun Road.flags(): Set<FlagId> = facts.filterIsInstance<Fact.Flagged>().map { it.flag }.toSet()

    private fun Placed.missing(road: Road): String = FlagExpr(condition()?.failing(road).orEmpty()).toString()

    private fun Placed.said(): String = place()?.let(words::place) ?: "with ${condition()}"
}

private const val TWO = 2
