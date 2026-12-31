package studio.script.compiler.check

import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.Held
import studio.script.model.story.Unheld
import studio.script.model.story.gaps

/**
 * A paper keeps its promise: a question about a stretch of time on it has one gap for an answer, the paper shows that gap
 * between two lines that stand under each other, and a line that lies is given away before the question.
 */
internal class CustodyCheck(
    private val input: SeasonInput,
    private val rows: LedgerRows,
    private val lines: LedgerLines,
) {
    private val talk = lines.talk

    /** A question about a paper, in one world in which it is asked. */
    private class Case(
        val question: InteractionDef,
        val paper: ReadPaper,
        val world: Set<FlagId>,
    )

    private val worlds = FlagWorlds(input, talk.player)
    private val names =
        input.source.cast.contacts
            .associate { it.id to it.name }

    fun check(): List<Problem> = twice() + input.episodes.flatMap(::questions)

    private fun twice(): List<Problem> =
        rows.hands.filter { it.thing }.groupBy { it.held.thing }.flatMap { (thing, hands) ->
            val sorted = hands.sortedBy { it.held.from }
            sorted.mapIndexedNotNull { index, two ->
                val fault = sorted.take(index).firstNotNullOfOrNull { twice(thing, it, two) }
                fault?.let { invalid(two.ref, it, ProblemCode.STORY_HELD_TWICE) }
            }
        }

    private fun twice(
        thing: String,
        one: Holding,
        two: Holding,
    ): String? {
        if (!one.held.meets(two.held)) return null
        val ways = worlds.of(listOf(one.held, two.held).flags())
        return when (ways.getOrNull()?.any { world -> one.held.isIn(world) && two.held.isIn(world) }) {
            true -> "Two people hold '$thing' at one time: ${one.taken()} (${one.ref.words()}) and ${two.taken()}"
            false -> null
            null -> ways.problemsOrEmpty().first().message
        }
    }

    private fun Holding.taken(): String = "${names[held.by]} from ${held.from.date} ${held.from.clock}"

    private fun SourceRef.words(): String = "$file:$line"

    private fun Held.isIn(world: Set<FlagId>): Boolean = given?.holds(world) != false

    private fun Held.meets(later: Held): Boolean {
        val end = until
        return by != later.by && (end == null || later.from < end)
    }

    private fun List<Held>.flags(): Set<FlagId> = flatMap { it.given?.flags.orEmpty() }.toSet()

    private fun questions(episode: LoweredEpisode): List<Problem> =
        episode.pack.ops.withIndex().flatMap { (pc, op) ->
            val question = (op as? Op.Ask)?.let { episode.pack.interactions[it.interaction] }
            val file = (episode.pack.direction["choice.$pc"]?.get("artifact") as? JsonPrimitive)?.content
            val papers = rows.papers.filter { file == "log(${it.paper.file.value})" }
            if (question?.options?.none { it.result == ChoiceResult.RIGHT } != false) return@flatMap emptyList()
            val place = Fact.Passed(episode.pack.header.episode, pc)
            val ref = episode.sources.refs[pc]
            papers.groupBy { it.paper.subject }.flatMap { (_, same) ->
                val flags = rows.held.filter { it.thing == same.first().paper.subject }.flags() + same.flags()
                val ways = worlds.of(flags, place)
                val unproven = (ways as? Outcome.Err)?.problems.orEmpty().map { invalid(ref, it.message, it.code) }
                val cases = ways.getOrNull().orEmpty().flatMap { world -> same.cases(question, world) }
                val liars = cases.map { it.paper }.distinct().mapNotNull { liar(it, talk.moment(ref)) }
                faults(cases, flags).map { invalid(ref, it, ProblemCode.BIND_FACT_INVALID) } + liars + unproven
            }
        }

    @JvmName("flagsOfPapers")
    private fun List<ReadPaper>.flags(): Set<FlagId> =
        flatMap {
            it.paper.given
                ?.flags
                .orEmpty()
        }.toSet()

    private fun List<ReadPaper>.cases(
        question: InteractionDef,
        world: Set<FlagId>,
    ): List<Case> =
        filter { it.paper.given?.holds(world) != false }.ifEmpty { take(ONE) }.map { Case(question, it, world) }

    /** What is wrong with a question about one thing, and in which world, unless it is wrong in all of them. */
    private fun faults(
        cases: List<Case>,
        flags: Set<FlagId>,
    ): List<String> {
        val all = cases.map { it.world }.toSet()
        val faults = cases.flatMap { case -> weigh(case).map { it to case.world } }
        return faults.groupBy({ it.first }, { it.second }).map { (words, where) ->
            if (where.toSet() == all) words else "In the world ${where.first().named(flags)}: $words"
        }
    }

    private fun weigh(case: Case): List<String> {
        val thing = case.paper.paper.subject
        val gaps = rows.held.gaps(thing, case.world)
        val gap =
            gaps.singleOrNull()
                ?: return listOf("The ledger has ${gaps.size} gaps for '$thing' here. A question needs exactly one")
        val missed = case.stretches { it == ChoiceResult.RIGHT }.any { !case.shows(gap, it) }
        val wrong = case.stretches { it != ChoiceResult.RIGHT }.any { case.shows(gap, it) }
        return listOfNotNull(
            "The right answer is not two neighbouring lines around the gap of '$thing'".takeIf { missed },
            "An answer that is called wrong is the gap of '$thing'".takeIf { wrong },
        )
    }

    private fun Case.stretches(result: (ChoiceResult) -> Boolean): List<Target.Time> =
        question.options.filter { result(it.result) }.flatMap { it.targets.filterIsInstance<Target.Time>() }

    /** Two lines that stand under each other, the gap begins after the first and ends with the second. */
    private fun Case.shows(
        gap: Unheld,
        answer: Target.Time,
    ): Boolean =
        paper.lines.zipWithNext().any { (one, two) ->
            one.at.clock == answer.from && two.at.clock == answer.to && one.at <= gap.from && two.at == gap.until
        }

    private fun liar(
        read: ReadPaper,
        asked: Moment?,
    ): Problem? {
        val paper = read.paper
        if (paper.forged.isEmpty() || asked == null) return null
        val message =
            if (paper.against.isEmpty()) {
                "The player has to see somewhere that this line lies. Name the line of the script with 'against'"
            } else {
                when (val seen = lines.seen(paper.against, asked)) {
                    Reach.Yes -> return null
                    Reach.Unknown -> return notChecked(lines.at("${read.path}.forged"), LIES)
                    Reach.No -> "The player sees only after the question that this line lies"
                    is Reach.Unless -> "The player never sees that this line lies${seen.lack()}"
                }
            }
        return invalid(lines.at("${read.path}.forged"), message, ProblemCode.BIND_FACT_INVALID)
    }

    private companion object {
        const val LIES = "Has the player always seen by then that this line lies?"
        const val ONE = 1
    }
}
