package studio.engine.vm

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Nothing
import studio.script.model.ir.Presentation
import studio.script.model.ir.Silence
import studio.script.model.story.fieldSilence

/** What the clock of the director and the check of the VM both read. */
internal fun EpisodePack.deadlineSeconds(index: Int): Int? =
    (choiceDirection(index)?.get("deadline") as? JsonPrimitive)?.intOrNull?.takeIf { it > ZERO }

/** The minute of the story at which the chance is gone, when the binder named one. */
internal fun EpisodePack.closesAt(index: Int): StoryInstant? =
    (choiceDirection(index)?.get("closesAt") as? JsonPrimitive)?.longOrNull?.let(::StoryInstant)

/**
 * Whoever sends this owns the clock: the director for a question with a deadline, the look log of an examination for one
 * that names only what an empty purse answers. What was recorded holds against every pack: an update may take the clock
 * away or name another option. If the recorded option is gone itself, the question closes and the evening goes on.
 */
internal fun Execution.timeout(input: Input.Timeout): String? {
    val index = input.interaction
    val def = open(index) ?: return "Interaction is not open"
    val option = (input.option ?: pack.silence(index))?.takeIf { it in def.options.indices }
    if (option == null) {
        val blocking = world.pending.interaction == index
        close(index, CloseReason.TIMED_OUT)
        if (blocking) advance()
        recordInput(Input.Timeout(index))
    } else {
        attempt(index, option)
        answer(index, option, retry = false, late = true)
        if (def.present == Presentation.ACTION) offerActionPin(index)
        recordInput(Input.Choose(index, option), def.options[option].result)
    }
    return null
}

/** The option that is played when nobody answers. Whoever picks it himself has given up, so it ends the question as well. */
internal fun EpisodePack.unanswered(index: Int): Int? =
    (choiceDirection(index)?.get("onTimeout") as? JsonPrimitive)?.intOrNull

/** Whether he can say nothing with a button. Where time is [running] for him and the question has some, the clock says it. */
public fun EpisodePack.saysNothing(
    interaction: Int,
    running: Boolean = true,
): Boolean {
    val question = interactions.getOrNull(interaction) ?: return false
    val waits = !running || deadlineSeconds(interaction) == null
    return waits && Silence.hasButton(question.present, question.tool) && question.options.any { Nothing in it.targets }
}

/** Why silence cannot end this question. It can where time runs, or where the writer says what an empty purse leads to. */
internal fun EpisodePack.silenceFault(interaction: Int): String? {
    val named = unanswered(interaction)
    return when {
        named == null -> "Interaction has no deadline".takeIf { deadlineSeconds(interaction) == null }
        named in interactions[interaction].options.indices -> null
        else -> "Timeout option is out of range"
    }
}

private fun EpisodePack.silence(interaction: Int): Int? = unanswered(interaction) ?: fieldSilence(interaction)

private const val ZERO = 0
