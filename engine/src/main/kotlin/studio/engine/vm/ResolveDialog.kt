package studio.engine.vm

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation
import studio.script.model.story.fieldSilence

/** What the clock of the director and the check of the VM both read. */
internal fun EpisodePack.deadlineSeconds(index: Int): Int? =
    (choiceDirection(index)?.get("deadline") as? JsonPrimitive)?.intOrNull?.takeIf { it > ZERO }

/** The minute of the story at which the chance is gone, when the binder named one. */
internal fun EpisodePack.closesAt(index: Int): StoryInstant? =
    (choiceDirection(index)?.get("closesAt") as? JsonPrimitive)?.longOrNull?.let(::StoryInstant)

/**
 * Whoever sends this owns the clock: the director for a question with a deadline, the look log of an examination for one
 * that names only what an empty purse answers. Replay needs nothing but the input.
 */
internal fun Execution.timeout(index: Int): String? {
    val def = open(index) ?: return "Interaction is not open"
    val named = (pack.choiceDirection(index)?.get("onTimeout") as? JsonPrimitive)?.intOrNull
    if (pack.deadlineSeconds(index) == null && named == null) return "Interaction has no deadline"
    val option = named ?: pack.fieldSilence(index)
    if (option == null) {
        val blocking = world.pending.interaction == index
        close(index, CloseReason.TIMED_OUT)
        if (blocking) advance()
        recordInput(Input.Timeout(index))
    } else {
        val selected = def.options.getOrNull(option) ?: return "Timeout option is out of range"
        attempt(index, option)
        answer(index, option, retry = false, late = true)
        if (def.present == Presentation.ACTION) offerActionPin(index)
        recordInput(Input.Choose(index, option), selected.result)
    }
    return null
}

private const val ZERO = 0
