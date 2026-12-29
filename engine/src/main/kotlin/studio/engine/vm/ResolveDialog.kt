package studio.engine.vm

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation

/** The director owns the clock. Replay only needs this input and the declared deadline. */
internal fun Execution.timeout(input: Input.Timeout): String? {
    val index = input.interaction
    val def = open(index) ?: return "Interaction is not open"
    val option = input.option ?: pack.timing(index, "onTimeout") ?: Input.UNANSWERED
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

internal fun EpisodePack.deadline(interaction: Int): Int? = timing(interaction, "deadline")?.takeIf { it > ZERO }

private fun EpisodePack.timing(
    interaction: Int,
    field: String,
): Int? = (choiceDirection(interaction)?.get(field) as? JsonPrimitive)?.intOrNull

private const val ZERO = 0
