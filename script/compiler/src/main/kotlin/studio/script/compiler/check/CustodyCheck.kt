package studio.script.compiler.check

import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.FlagId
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
    private val talk = lines.readable.talk

    /** A question about a paper, in one world in which it is asked. */
    private class Case(
        val at: Moment,
        val ref: SourceRef,
        val question: InteractionDef,
        val paper: ReadPaper,
        val world: Set<FlagId>,
    )

    fun check(): List<Problem> = twice() + input.episodes.flatMap(::cases).flatMap(::judge)

    private fun twice(): List<Problem> =
        rows.hands
            .filter { it.thing }
            .groupBy { it.held.thing }
            .flatMap { (thing, hands) ->
                val sorted = hands.sortedBy { it.held.from }
                sorted
                    .filterIndexed { index, two -> sorted.take(index).any { it.held.meets(two.held) } }
                    .map { invalid(it.ref, "Two people hold '$thing' at one time", ProblemCode.STORY_HELD_TWICE) }
            }

    /** Only when both are true for certain in one world. */
    private fun Held.meets(later: Held): Boolean {
        val mine = given?.terms.orEmpty().toSet()
        val other =
            later.given
                ?.terms
                .orEmpty()
                .toSet()
        val together = mine.containsAll(other) || other.containsAll(mine)
        val end = until
        return by != later.by && together && (end == null || later.from < end)
    }

    private fun cases(episode: LoweredEpisode): List<Case> =
        episode.pack.ops.withIndex().flatMap { (pc, op) ->
            val question = (op as? Op.Ask)?.let { episode.pack.interactions[it.interaction] }
            val file = (episode.pack.direction["choice.$pc"]?.get("artifact") as? JsonPrimitive)?.content
            val papers = rows.papers.filter { file == "log(${it.paper.file.value})" }
            if (question == null || papers.isEmpty()) return@flatMap emptyList()
            val start = talk.chapters.first { it.number == episode.pack.header.episode }
            val at = Moment(start.ops.first + pc)
            val here = talk.given(at).filterNot { it.negated }.mapTo(mutableSetOf()) { it.flag }
            val sure = papers.filter { it.paper.given?.holds(here) != false }
            sure.ifEmpty { papers }.map { paper ->
                val more =
                    paper.paper.given
                        ?.terms
                        .orEmpty()
                        .filterNot { it.negated }
                        .map { it.flag }
                Case(at, episode.sources.refs[pc], question, paper, here + more)
            }
        }

    private fun judge(case: Case): List<Problem> {
        val right = case.stretches { it == ChoiceResult.RIGHT }
        if (right.isEmpty()) return emptyList()
        val thing = case.paper.paper.subject
        val gap = rows.held.gaps(thing, case.world).singleOrNull()
        val problems = mutableListOf<Problem>()
        if (gap == null) {
            val found = rows.held.gaps(thing, case.world).size
            problems.add(case.fault("The ledger has $found gaps for '$thing' here. A question needs exactly one"))
        } else {
            if (right.any { !case.shows(gap, it) }) {
                problems.add(case.fault("The right answer is not two neighbouring lines around the gap of '$thing'"))
            }
            if (case.stretches { it != ChoiceResult.RIGHT }.any { case.shows(gap, it) }) {
                problems.add(case.fault("An answer that is called wrong is the gap of '$thing'"))
            }
        }
        return problems + listOfNotNull(liar(case))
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

    private fun liar(case: Case): Problem? {
        val paper = case.paper.paper
        if (paper.forged.isEmpty()) return null
        val ref = lines.at("${case.paper.path}.forged")
        val message =
            if (paper.against.isEmpty()) {
                "The player has to see somewhere that this line lies. Name the line of the script with 'against'"
            } else {
                when (val seen = lines.seen(paper.against, case.at)) {
                    Reach.Yes -> return null
                    Reach.No -> "The player sees only after the question that this line lies"
                    is Reach.Unless -> "In the world ${seen.flags} the player never sees that this line lies"
                }
            }
        return invalid(ref, message, ProblemCode.BIND_FACT_INVALID)
    }

    private fun Case.fault(message: String) = invalid(ref, message, ProblemCode.BIND_FACT_INVALID)
}
