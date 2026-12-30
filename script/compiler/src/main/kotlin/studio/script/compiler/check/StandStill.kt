package studio.script.compiler.check

import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.report.Asking
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target

/**
 * The story waits for him, and all he could answer with waits for the story. No writer can mean that, so neither `# MEANT`
 * nor [KnownFindings] opens it. It takes a question without another way on: no wrong option that counts, no clock, nothing he
 * may leave, and no list. An action has none. A tool has one after some misses, or its answers stand on its page, unless
 * the writer keeps the list shut.
 */
internal class StandStill(
    private val input: SeasonInput,
    private val things: Things,
    private val roads: RoadsWithout,
) {
    private val unopened = ActionCheck.unopened(input.tree)
    private val choices = input.choices().associateBy { (_, asked) -> asked.pack.header.episode to asked.index }

    fun problem(
        at: Spot,
        question: Int,
    ): Problem? {
        val episode = input.episodes[at.episode]
        val (choice, asked) = choices[episode.pack.header.episode to question] ?: return null
        val way = Asking.of(asked.pack, question)?.takeIf { asked.waits(at.pc, it) } ?: return null
        val given =
            choice.item.options.indices
                .filter { asked.settles(asked.question.options[it].result) }
                .flatMap { choice.given(it, asked, way) }
        val ways = things.needs(at, asked.question, given).map { needs -> needs.map { it.orStillOpen(at) } }
        if (ways.isEmpty() || ways.any { it.isEmpty() }) return null
        // With too many flags such a road may not be there at all.
        val found = roads.find(at, ways)?.takeIf { it.tooMany == null } ?: return null
        val message = "On ${found.on} nobody gets past this question: ${ways.flatten().missing()}. $ON"
        return Problem(ProblemCode.STORY_ANSWER_WAITS, Severity.WARNING, message, episode.sources.refs[at.pc])
    }

    /** An action hears only of what he can touch. A tool takes all its targets, or [AnswerHands] has said so. */
    private fun InteractionBinding.given(
        option: Int,
        asked: AskedAt,
        way: Asking,
    ): List<Target> {
        val targets = asked.question.options[option].targets
        if (way != Asking.ACTION) return targets
        val written = options[option]?.targets.orEmpty()
        return targets.zip(written).filter { (_, raw) -> AnswerHands.touches(raw, asked, unopened) }.map { it.first }
    }

    private fun AskedAt.waits(
        pc: Int,
        way: Asking,
    ): Boolean {
        val rules = pack.direction["choice.$pc"].orEmpty()
        val shut = way == Asking.ACTION || rules["optionPolicy"] == JsonPrimitive("never")
        return shut && question.resolve != Resolution.OPTIONAL && CLOCKS.none(rules::containsKey)
    }

    private fun AskedAt.settles(result: ChoiceResult) =
        question.resolve != Resolution.RETRY || result != ChoiceResult.WRONG

    /** What he may still do while the story waits here is not lost. */
    private fun Thing.orStillOpen(at: Spot): Thing {
        val pack = input.episodes[at.episode].pack
        val still =
            from.map { spot ->
                val open = spot.option != null && spot.episode == at.episode && spot.pc < at.pc
                if (open && (pack.openUntil(spot.pc) ?: spot.pc) > at.pc) spot.copy(option = null) else spot
            }
        return Thing(name, still.toSet(), comes)
    }

    private companion object {
        /** Either of them ends a question by itself. */
        val CLOCKS = listOf("deadline", "onTimeout")
        const val ON = "Ask it later, or give him another way on"
    }
}
