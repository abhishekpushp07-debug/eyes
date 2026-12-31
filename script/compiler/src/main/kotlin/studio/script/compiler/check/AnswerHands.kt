package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.Asking
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Resolution

/**
 * Decision 138: an answer that no hand can give to a question asked like this, alone or inside another one. The rows ANSWER
 * of `abilities.tsv` say which those are. A draft hears of it at the line of the answer, and a release stops, see `HELD` in
 * the emitter. An option with another answer that he can give is well: he gets on.
 */
internal object AnswerHands : SeasonCheck {
    private const val UNBOUND =
        "Nobody can answer this action, because he is asked again after a wrong thing, " +
            "and no other option names one that he can touch. Add targets = ['thread(...)'] to it"
    private const val THREAD = "thread"
    private val quoted = Regex("\"[^\"]*\"")

    /** A head, and what stands in its bracket or in that of a file inside: `file(x)` and `details(file(x))` are both about x. */
    private val form = Regex("([a-z]+)\\((?=\\s*(?:file\\(\\s*)?([^(),]*))")

    override fun check(input: SeasonInput): List<Problem> {
        // An action that names nothing to touch at all has its word already.
        val idle = ActionCheck.stops(input.tree).map { it.ref }
        val unopened = ActionCheck.unopened(input.tree)
        return input.choices().filter { (choice, _) -> choice.block.ref !in idle }.flatMap { (choice, asked) ->
            Asking.of(asked.pack, asked.index)?.let { choice.faults(it, asked, unopened) }.orEmpty()
        }
    }

    private fun InteractionBinding.faults(
        way: Asking,
        asked: AskedAt,
        unopened: Set<String>,
    ): List<Problem> {
        val met = way == Asking.ACTION && isMet(asked, unopened)
        val told =
            options.values.flatMap { option ->
                val lacks = option.targets.map { way.lacks(it, asked) }
                val none = if (null in lacks) emptyList() else lacks.filterNotNull().distinct()
                none.filterNot { met && !it.waits }.map { it.fault(option.ref ?: block.ref) }
            }
        if (way != Asking.ACTION || met || told.isNotEmpty()) return told
        return listOf(Problem(ProblemCode.STORY_ANSWER_WAITS, Severity.WARNING, UNBOUND, block.ref))
    }

    /**
     * One thing to touch is enough for an action. With words that nobody types there a writer says that the player lets it be.
     * Where he is asked again after a wrong answer, the thing has to be another one. A conversation that nobody opens is none.
     */
    private fun InteractionBinding.isMet(
        asked: AskedAt,
        unopened: Set<String>,
    ): Boolean =
        asked.question.options.withIndex().any { (index, option) ->
            val counts = asked.question.resolve != Resolution.RETRY || option.result != ChoiceResult.WRONG
            counts && options[index]?.targets.orEmpty().any { touches(it, asked, unopened) }
        }

    /** Whether an action hears of what [raw] names. */
    fun touches(
        raw: String,
        asked: AskedAt,
        unopened: Set<String>,
    ): Boolean =
        forms(raw).none { (head, thing) -> head == THREAD && thing in unopened } &&
            Asking.ACTION.lacks(raw, asked) == null

    /** What no hand gives here, and whether somebody will bring one. */
    private data class Lack(
        val words: String,
        val waits: Boolean = false,
    )

    /** The first form in [raw] that has no hand, from the outside in. */
    private fun Asking.lacks(
        raw: String,
        asked: AskedAt,
    ): Lack? =
        forms(raw).firstNotNullOfOrNull { (head, thing) ->
            lacks(head, asked.panel(thing))?.let { lack(it) } ?: asked.question.refuses(head)
        }

    /** A camera has its hand in a film, and nobody can lay it on the table of another tool. */
    private fun InteractionDef.refuses(head: String): Lack? {
        if (Abilities.takes(tool, head)) return null
        val taken = Abilities.takes(tool).joinToString { "$it(..)" }
        return Lack("No hand can give $head(..) to the tool $tool, so write what it takes: $taken")
    }

    private fun forms(raw: String): Sequence<Pair<String, String>> =
        form.findAll(raw.replace(quoted, "")).map { it.destructured.run { component1() to component2().trim() } }

    private fun Asking.lack(row: Abilities.Row): Lack {
        val waits = row.hands.getValue(this).word == "waits"
        val yet = if (waits) " yet" else ""
        return Lack("No hand can give ${row.form} to $told$yet, so ${row.instead}", waits)
    }

    private fun Lack.fault(ref: SourceRef) = Problem(ProblemCode.STORY_ANSWER_WAITS, Severity.WARNING, words, ref)
}
