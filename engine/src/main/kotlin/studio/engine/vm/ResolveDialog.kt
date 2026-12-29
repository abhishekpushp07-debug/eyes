package studio.engine.vm

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.field.fieldSilence
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation

/**
 * Whoever sends this owns the clock: the director for a question with a deadline, the look log of an examination for one
 * that names only what an empty purse answers. Replay needs nothing but the input.
 */
internal fun Execution.timeout(input: Input.Timeout): String? {
    val index = input.interaction
    val def = open(index) ?: return "Interaction is not open"
    val option = input.option ?: pack.silence(index) ?: Input.UNANSWERED
    if (option == Input.UNANSWERED) {
        val blocking = world.pending.interaction == index
        close(index, CloseReason.TIMED_OUT)
        if (blocking) advance()
        recordInput(Input.Timeout(index))
    } else {
        val selected = def.options.getOrNull(option) ?: return "Timeout option is out of range"
        attempt(index, option)
        answer(index, option, retry = false)
        if (def.present == Presentation.ACTION) offerActionPin(index)
        recordInput(Input.Choose(index, option), selected.result)
    }
    return null
}

/** Time runs here, or the writer says what an empty purse leads to. */
internal fun EpisodePack.endsInSilence(interaction: Int): Boolean =
    deadline(interaction) != null || timing(interaction, "onTimeout") != null

private fun EpisodePack.silence(interaction: Int): Int? = timing(interaction, "onTimeout") ?: fieldSilence(interaction)

internal fun EpisodePack.deadline(interaction: Int): Int? = timing(interaction, "deadline")?.takeIf { it > ZERO }

private fun EpisodePack.timing(
    interaction: Int,
    field: String,
): Int? = (choiceDirection(interaction)?.get(field) as? JsonPrimitive)?.intOrNull

private const val ZERO = 0
