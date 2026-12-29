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
internal fun Execution.timeout(index: Int): String? {
    val def = open(index) ?: return "Interaction is not open"
    val fields = pack.choiceDirection(index)
    val deadline = (fields?.get("deadline") as? JsonPrimitive)?.intOrNull ?: ZERO
    val named = pack.unanswered(index)
    if (deadline <= ZERO && named == null) return "Interaction has no deadline"
    val option = named ?: pack.fieldSilence(index)
    if (option == null) {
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

/** The option that is played when nobody answers. Whoever picks it himself has given up, so it ends the question as well. */
internal fun EpisodePack.unanswered(index: Int): Int? =
    (choiceDirection(index)?.get("onTimeout") as? JsonPrimitive)?.intOrNull

private const val ZERO = 0
