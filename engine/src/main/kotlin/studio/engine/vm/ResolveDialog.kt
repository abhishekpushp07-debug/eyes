package studio.engine.vm

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.field.fieldSilence
import studio.script.model.ir.Presentation

/** The director owns the clock. Replay only needs this input and the declared deadline. */
internal fun Execution.timeout(index: Int): String? {
    val def = open(index) ?: return "Interaction is not open"
    val fields = pack.choiceDirection(index)
    val deadline = (fields?.get("deadline") as? JsonPrimitive)?.intOrNull
    if (deadline == null || deadline <= ZERO) return "Interaction has no deadline"
    val option = (fields["onTimeout"] as? JsonPrimitive)?.intOrNull ?: pack.fieldSilence(index)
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

private const val ZERO = 0
