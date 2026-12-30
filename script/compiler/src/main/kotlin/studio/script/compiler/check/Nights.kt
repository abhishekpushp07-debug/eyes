package studio.script.compiler.check

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.script.compiler.bind.invalid
import studio.script.compiler.bind.known
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Written
import studio.script.compiler.lower.player
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Moment
import studio.script.model.story.StoryLine
import studio.script.model.story.SuspectBook
import studio.script.model.story.SuspectTable

/** The question of a night on one [road], or on every road when that is null. */
internal class NightAsk(
    val road: FlagExpr?,
    val asks: InteractionDef,
    val ref: SourceRef,
)

/** One row of the book, with the [name] that he reads. */
private class Suspect(
    val row: SuspectBook.Row,
    val name: String,
    val ref: SourceRef,
)

/** What a player remembers of his road at night: the flags he has, of those that decide whom he knows. */
private typealias Memory = Map<Set<FlagId>, List<Suspect>>

/**
 * Whom he can name on each night, read from the roads through the evenings so far: nobody whom he has not met on his own.
 * A question can stand on flags only. Where they do not tell two players apart who know different people, the writer hears it.
 */
internal class Nights(
    source: TitleSource,
    episodes: List<LoweredEpisode>,
    private val book: Written<SuspectBook>,
) {
    private val evenings = episodes.sortedBy { it.number }
    private val player = source.player
    private val rows =
        book.value.suspect
            .mapIndexed { index, row -> Suspect(row, source.known(row), book.at("suspect[$index]")) }
            .filter { it.row.from.isIn(evenings) }
    private val problems = mutableListOf<Problem>()
    private val named = mutableSetOf<Suspect>()

    /** The evenings with their questions. [again] lowers one of them anew, for its last line moves down. */
    fun ask(again: (LoweredEpisode, List<NightAsk>) -> Outcome<LoweredEpisode>): Outcome<List<LoweredEpisode>> {
        val done = mutableListOf<LoweredEpisode>()
        for (evening in evenings) {
            val nights = if (evening === evenings.last()) emptyList() else tonight(done + evening)
            val asked = if (nights.isEmpty()) Outcome.Ok(evening) else again(evening, nights)
            problems.addAll(asked.problemsOrEmpty())
            done.add(asked.getOrNull() ?: evening)
        }
        rows.forEach(::check)
        return if (problems.isEmpty()) Outcome.Ok(done) else Outcome.Err(problems.distinctBy { it.ref })
    }

    private fun check(row: Suspect) {
        val others = rows.takeWhile { it != row }.filter { it.row.contact != row.row.contact }.map { it.name }
        if (row.row.contact == player) fault(row, "He cannot suspect himself.")
        if (row.name in others + book.value.nobody) {
            fault(row, "Somebody else is called \"${row.name}\" too. Give one a name of his own.")
        }
        if (row !in named) fault(row, "\"${row.name}\" stands in no question: $NEVER")
    }

    private fun fault(
        row: Suspect,
        text: String,
    ) = problems.add(invalid(row.ref, text))

    private fun tonight(evenings: List<LoweredEpisode>): List<NightAsk> {
        val packs = evenings.map { it.pack }
        val moments = rows.flatMap { listOfNotNull(it.row.from, it.row.until) }
        val passed = moments.mapNotNull { it.line?.place(evenings) }
        val told =
            passed.flatMap { packs.guards(it) }.flatMap { it?.flags.orEmpty() } +
                moments.flatMap { it.flags?.flags.orEmpty() }
        val end = Fact.Passed(evenings.last().number, packs.last().ops.lastIndex)
        return when (val roads = Roads.of(packs, passed + told.map(Fact::Flagged) + end, player)) {
            is Outcome.Ok -> {
                split(memory(roads.value.at(end), told.toSet(), evenings), emptyList())
            }

            is Outcome.Err -> {
                problems.addAll(roads.problems.map { it.copy(ref = book.at("ask")) })
                emptyList()
            }
        }
    }

    private fun memory(
        roads: List<Road>,
        told: Set<FlagId>,
        evenings: List<LoweredEpisode>,
    ): Memory =
        roads
            .groupBy { road ->
                told.filterTo(mutableSetOf()) { Fact.Flagged(it) in road.facts }
            }.mapValues { (_, same) ->
                val known = same.associateWith { road -> rows.filter { it.isKnown(road, evenings) } }
                val some = known.values.flatten().firstOrNull { one -> known.values.any { one !in it } }
                if (some != null) {
                    val without = known.entries.first { some !in it.value }.key
                    fault(
                        some,
                        "${UNTOLD.format(some.name, evenings.last().number)}${RoadWords(evenings).example(without)}",
                    )
                }
                known.values.first()
            }

    private fun Suspect.isKnown(
        road: Road,
        evenings: List<LoweredEpisode>,
    ): Boolean = row.from.has(road, evenings) && row.until?.has(road, evenings) != true

    private fun Moment.has(
        road: Road,
        evenings: List<LoweredEpisode>,
    ): Boolean =
        line?.let { line -> line.place(evenings)?.let { it in road.facts } ?: false }
            ?: checkNotNull(flags).terms.all { (Fact.Flagged(it.flag) in road.facts) != it.negated }

    /** The line stands where it stood, but what follows a question of an earlier night has moved down. */
    private fun StoryLine.place(evenings: List<LoweredEpisode>): Fact.Passed? {
        val here = evenings.first().pack.header
        if (season != here.season) return null
        val ref =
            this@Nights
                .evenings
                .first { it.number == episode }
                .sources.refs[pc]
        return evenings.firstOrNull { it.number == episode }?.place(ref)
    }

    /** One question for all who know the same people. Otherwise the flag that parts them best stands in front. */
    private fun split(
        memory: Memory,
        road: List<FlagExpr.Term>,
    ): List<NightAsk> {
        memory.values
            .distinct()
            .singleOrNull()
            ?.let { return listOfNotNull(question(it, road)) }
        val sides =
            memory.keys
                .flatten()
                .toSet()
                .associateWith { flag -> memory.entries.partition { flag in it.key } }
        val (flag, best) =
            sides.entries
                .filter { (_, side) -> side.first.isNotEmpty() && side.second.isNotEmpty() }
                .minBy { (_, side) -> side.toList().sumOf { half -> half.map { it.value }.distinct().size } }
        val (having, lacking) = best
        return split(having.associate { it.toPair() }, road + FlagExpr.Term(flag, negated = false)) +
            split(lacking.associate { it.toPair() }, road + FlagExpr.Term(flag, negated = true))
    }

    private fun question(
        people: List<Suspect>,
        road: List<FlagExpr.Term>,
    ): NightAsk? {
        if (people.size < TWO) return null
        named.addAll(people)
        val twice =
            people.firstOrNull { one ->
                people.takeWhile { it != one }.any { it.row.contact == one.row.contact }
            }
        if (twice != null) fault(twice, "\"${twice.name}\" stands twice in one question. $TWICE")
        val options =
            people.mapIndexed { index, one ->
                OptionDef(one.name, targets = listOf(Target.Pick(index)), flags = listOfNotNull(one.row.flag))
            } + OptionDef(book.value.nobody, targets = listOf(Target.Pick(people.size)))
        val asks =
            InteractionDef(Presentation.CARD, SuspectTable.NIGHT, Resolution.COMMIT, book.value.ask, null, options)
        return NightAsk(road.takeIf { it.isNotEmpty() }?.let(::FlagExpr), asks, book.at("ask"))
    }

    private companion object {
        const val TWO = 2
        const val NEVER =
            "the last evening asks nothing, and on the others he is not there yet, no longer there, or the only one."
        const val TWICE = "Let the first end before the second begins."
        const val UNTOLD =
            "\"%s\" is known to some at the end of episode %d and not to others, and no flag tells which. " +
                "Take a moment that everybody sees, or one with a flag."
    }
}

private val LoweredEpisode.number: Int get() = pack.header.episode

/** A line of this season, or a condition that this season can bring about. */
private fun Moment.isIn(evenings: List<LoweredEpisode>): Boolean =
    line?.let {
        it.season ==
            evenings
                .first()
                .pack.header.season
    }
        ?: checkNotNull(flags).terms.filterNot { it.negated }.all { term ->
            evenings.any { it.pack.interactions.any { ask -> ask.options.any { option -> term.flag in option.flags } } }
        }
