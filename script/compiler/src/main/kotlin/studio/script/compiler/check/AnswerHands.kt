package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.Asking
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Resolution

/**
 * Decision 138: an answer that no hand can give to a question asked like this, alone or inside another one. The rows ANSWER
 * of `abilities.tsv` say which those are. A draft hears of it at the line of the answer, and a release stops, see `HELD` in
 * the emitter. An option with another answer that he can give is well: he gets on.
 */
internal object AnswerHands : SeasonCheck {
    private const val PANEL = "details"
    private val quoted = Regex("\"[^\"]*\"")
    private val head = Regex("([a-z]+)\\(")

    override fun check(input: SeasonInput): List<Problem> {
        // An action that names nothing to touch at all has its word already.
        val idle = ActionCheck.stops(input.tree).map { it.ref }
        return input.choices().filter { (choice, _) -> choice.block.ref !in idle }.flatMap { (choice, asked) ->
            Asking.of(asked.pack, asked.index)?.let { choice.faults(it, asked) }.orEmpty()
        }
    }

    private fun InteractionBinding.faults(
        way: Asking,
        asked: AskedAt,
    ): List<Problem> =
        options.values.flatMap { option ->
            val lacks = option.targets.map { way.lacks(it) }
            val told = if (null in lacks) emptyList() else lacks.filterNotNull().distinct()
            told
                .filterNot { way == Asking.ACTION && !way.waits(it) && asked.isMet() }
                .map { way.fault(it, option.ref ?: block.ref) }
        }

    /**
     * One thing to touch is enough for an action. With words that nobody types there a writer says that the player lets it be.
     * Where he is asked again until he is right, the thing has to be a right one.
     */
    private fun AskedAt.isMet(): Boolean =
        question.resolve != Resolution.RETRY ||
            question.options.any { option ->
                option.result == ChoiceResult.RIGHT && option.targets.any { Asking.hasHand(it, pack, index) }
            }

    /** The first form in [raw] that has no hand, from the outside in. What a panel is about is not handed in. */
    private fun Asking.lacks(raw: String): String? {
        val heads = head.findAll(raw.replace(quoted, "")).map { it.groupValues.last() }.toList()
        val given = if (heads.firstOrNull() == PANEL) listOf(PANEL) else heads
        return given.firstOrNull { !reaches(it) }
    }

    private fun Asking.waits(answer: String) = hand(answer)?.word == "waits"

    private fun Asking.fault(
        answer: String,
        ref: SourceRef,
    ): Problem {
        val yet = if (waits(answer)) " yet" else ""
        val message = "No hand can give $answer(..) to $told$yet, so ${Abilities.answer(answer)?.instead}"
        return Problem(ProblemCode.STORY_ANSWER_WAITS, Severity.WARNING, message, ref)
    }
}
