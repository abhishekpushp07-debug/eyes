package studio.engine.vm

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation

/** What the clock of the director and the check of the VM both read. */
internal fun EpisodePack.deadlineSeconds(index: Int): Int? =
    (choiceDirection(index)?.get("deadline") as? JsonPrimitive)?.intOrNull?.takeIf { it > ZERO }

/** The minute of the story at which the chance is gone, when the binder named one. */
internal fun EpisodePack.closesAt(index: Int): StoryInstant? =
    (choiceDirection(index)?.get("closesAt") as? JsonPrimitive)?.longOrNull?.let(::StoryInstant)

/** The director owns the clock. Replay only needs this input and the declared deadline. */
internal fun Execution.timeout(index: Int): String? {
    val def = open(index) ?: return "Interaction is not open"
    pack.deadlineSeconds(index) ?: return "Interaction has no deadline"
    val option = (pack.choiceDirection(index)?.get("onTimeout") as? JsonPrimitive)?.intOrNull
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
