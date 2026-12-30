package studio.script.compiler.check

import studio.kernel.Problem
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Silence

/**
 * Decision 141: he says nothing by letting the clock run out, or with a button that says it for him. A question that has
 * neither would wait for that answer for ever.
 */
internal object SilenceCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> =
        input.choices().filter { (choice, _) -> choice.silent.isNotEmpty() }.mapNotNull { (choice, asked) ->
            choice.fault(asked.question)?.let { invalid(choice.block.ref, it) }
        }

    private fun InteractionBinding.fault(asked: InteractionDef): String? {
        val end = onTimeout
        return when {
            end != null && end !in silent -> {
                "When the time is over he has said nothing, so onTimeout = true belongs to the option with nothing()"
            }

            end == null && !asked.hasButton() -> {
                "Nobody can say nothing here. Give the question a deadline, or ask it as a card"
            }

            else -> {
                null
            }
        }
    }

    /** On a card and in a chat each option is a button already. */
    private fun InteractionDef.hasButton() =
        Silence.hasButton(present, tool) ||
            (present != Presentation.TOOL && present != Presentation.PROOF)
}

/** A question in its pack. */
internal class AskedAt(
    val pack: EpisodePack,
    val index: Int,
) {
    val question: InteractionDef get() = pack.interactions[index]
}

/** Every bound question of the season with the one in the packs that the story asks for it. */
internal fun SeasonInput.choices(): List<Pair<InteractionBinding, AskedAt>> =
    tree.episodes.flatMap { episode ->
        val told = episodes.find { it.pack.header.episode == episode.number }
        episode.bindings.overrides.choices.values
            .mapNotNull { choice -> told?.asked(choice)?.let { choice to it } }
    }

private fun LoweredEpisode.asked(choice: InteractionBinding): AskedAt? {
    val asks = pack.ops.zip(sources.refs).filter { (_, ref) -> ref == choice.item.ref }
    return asks.firstNotNullOfOrNull { (op, _) -> op as? Op.Ask }?.let { AskedAt(pack, it.interaction) }
}
