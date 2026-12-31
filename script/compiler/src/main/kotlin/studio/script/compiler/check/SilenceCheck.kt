package studio.script.compiler.check

import studio.kernel.Problem
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Silence

/**
 * Decision 141: he says nothing by letting the clock run out, or with a button that says it for him. Whoever listens to the
 * screen has no clock, so a question without a place for the button would wait for that silence for ever.
 */
internal object SilenceCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> =
        input.tree.episodes.flatMap { episode ->
            val told = input.episodes.find { it.pack.header.episode == episode.number }
            episode.bindings.overrides.choices.values
                .filter { it.silent.isNotEmpty() }
                .mapNotNull { choice -> told?.fault(choice)?.let { invalid(choice.block.ref, it) } }
        }

    private fun LoweredEpisode.fault(choice: InteractionBinding): String? {
        var place: OpContext = OpContext.InScene
        for ((op, ref) in pack.ops.zip(sources.refs)) {
            if (op is Op.Enter) place = op.context
            if (op is Op.Ask && ref == choice.item.ref) return choice.fault(pack.interactions[op.interaction], place)
        }
        return null
    }

    private fun InteractionBinding.fault(
        asked: InteractionDef,
        place: OpContext,
    ): String? {
        val end = onTimeout
        return when {
            end != null && end !in silent -> {
                "When the time is over he has said nothing, so onTimeout = true belongs to the option with nothing()"
            }

            // The page of an objection has its own word to let it pass, and counts the breath in which it can be said.
            asked.tool == OBJECTION && end != null -> {
                null
            }

            !asked.hasButton(place) -> {
                "Nobody can say nothing here once the clock is off. Ask it as a card"
            }

            else -> {
                null
            }
        }
    }

    /** On a card and in a chat each option is a button already. The line over the phone that carries the other one is not there in a scene. */
    private fun InteractionDef.hasButton(place: OpContext) =
        when (present) {
            Presentation.TOOL, Presentation.PROOF, Presentation.ACTION -> {
                place != OpContext.InScene && Silence.hasButton(present, tool)
            }

            else -> {
                true
            }
        }

    private const val OBJECTION = "objection"
}
