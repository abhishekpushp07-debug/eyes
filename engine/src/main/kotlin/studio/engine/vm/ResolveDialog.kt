package studio.engine.vm

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import studio.engine.field.fieldSilence
import studio.engine.world.EpisodeResult
import studio.engine.world.World
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation

/** What the clock of the director and the check of the VM both read. */
internal fun EpisodePack.deadlineSeconds(index: Int): Int? =
    (choiceDirection(index)?.get("deadline") as? JsonPrimitive)?.intOrNull?.takeIf { it > ZERO }

/** The minute of the story at which the chance is gone, when the binder named one. */
internal fun EpisodePack.closesAt(index: Int): StoryInstant? =
    (choiceDirection(index)?.get("closesAt") as? JsonPrimitive)?.longOrNull?.let(::StoryInstant)

/** Whether this question has a time that can pass: a clock, or only the option that an empty purse answers with. */
internal fun EpisodePack.runsOut(index: Int): Boolean = deadlineSeconds(index) != null || namedForSilence(index) != null

private fun EpisodePack.namedForSilence(index: Int): Int? =
    (choiceDirection(index)?.get("onTimeout") as? JsonPrimitive)?.intOrNull

/**
 * Whoever sends this owns the clock: the director for a question with a deadline, the look log of an examination for one
 * that names only what an empty purse answers. What was recorded holds against every pack: an update may take the clock
 * away or name another option. If the recorded option is gone itself, the question closes and the evening goes on.
 */
internal fun Execution.timeout(input: Input.Timeout): String? {
    val index = input.interaction
    val def = open(index) ?: return "Interaction is not open"
    val named = if (input.option == null) pack.namedForSilence(index) ?: pack.fieldSilence(index) else null
    if (named != null && named !in def.options.indices) return "Timeout option is out of range"
    val option = named ?: input.option?.takeIf { it in def.options.indices }
    if (option == null) {
        val blocking = world.pending.interaction == index
        close(index, CloseReason.TIMED_OUT)
        if (blocking) advance()
        recordInput(Input.Timeout(index))
    } else {
        attempt(index, option)
        answer(index, option, retry = false)
        if (def.present == Presentation.ACTION) offerActionPin(index)
        recordInput(Input.Choose(index, option), def.options[option].result)
    }
    return null
}

/** What somebody sends knows nothing yet of what will come of it. */
internal fun Input.sent(): Input = if (this is Input.Timeout) Input.Timeout(interaction) else this

/** What the journal keeps: the same input, and for a timeout what came of it. */
internal fun Input.happened(after: World): Input =
    if (this is Input.Timeout) timedOut(interaction, after.pending.attempt(interaction).settled) else this

/** A finished evening tells it in its result. One that says nothing of this question leaves it to the pack. */
internal fun EpisodeResult.timeout(index: Int): Input.Timeout =
    attempts.find { it.index == index }?.let { timedOut(index, it.settled) } ?: Input.Timeout(index)

private fun timedOut(
    index: Int,
    option: Int?,
) = Input.Timeout(index, option ?: CLOSED)

private const val CLOSED = -1
private const val ZERO = 0
