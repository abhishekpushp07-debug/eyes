package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable
import studio.engine.save.SavedList
import studio.engine.world.Answered
import studio.engine.world.AttemptState
import studio.engine.world.World
import studio.script.model.ir.Phrase
import studio.script.model.ir.Target
import studio.script.model.ir.parts

/** An accepted input extends a journal. Older versions remain valid replay points. */
@Serializable
public data class Journal(
    @Serializable(with = SavedList::class)
    val inputs: PersistentList<Input> = persistentListOf(),
) {
    public fun append(input: Input): Journal = Journal(inputs.adding(input))

    /** Session entry point. An ignored phone navigation is an accepted no-op. */
    public fun append(
        input: Input,
        before: World,
        after: Step,
    ): Journal = if (before === after.world) this else append(input.asHistory(before, after.world))
}

/**
 * What a journal keeps is what came of an input, never something to be judged again: an update may have changed the
 * words, the options and the limits since. Of an answer it keeps the option and, where that cannot say it, the thing.
 */
private fun Input.asHistory(
    before: World,
    after: World,
): Input =
    when (this) {
        is Input.Submit -> after.answerSince(before) ?: refused(before)
        is Input.Act -> after.answerSince(before) ?: this
        is Input.Present, is Input.Choose -> after.shownSince(before) ?: this
        is Input.Timeout -> copy(option = after.answered(before, interaction).option())
        is Input.Fill -> signed(after)
        else -> this
    }

private fun Input.Submit.refused(world: World): Input = copy(target = world.refused(target), option = Input.UNANSWERED)

/** A page that the script could not take has no result. */
private fun Input.Fill.signed(world: World): Input =
    world.pages[page]?.let { Input.Fill.signed(page, it.signed) } ?: this

/** A proof that was taken from the list is a proof as well. */
private fun World.shownSince(before: World): Input? {
    val (interaction, attempt) =
        pending.attempts.entries.firstOrNull { (index, now) -> now.pins != before.pending.attempt(index).pins }
            ?: return null
    val left = attempt.anchor?.let { patience[it.contact] }
    val cost = attempt.fell != null || attempt.state == AttemptState.EXHAUSTED || patience != before.patience
    return Input.Present(interaction, attempt.pins.last(), attempt.fell ?: Input.UNANSWERED, left.takeIf { cost })
}

private fun Answered?.option(): Int = this?.option ?: Input.UNANSWERED

private fun World.answerSince(before: World): Input? {
    for (index in pending.attempts.keys) {
        val answer = answered(before, index) ?: continue
        val given = answer.given ?: return Input.Choose(index, answer.option)
        return Input.Submit(index, given, option = answer.option)
    }
    return null
}

private fun World.answered(
    before: World,
    interaction: Int,
): Answered? {
    val answers = pending.attempt(interaction).answers
    return answers.lastOrNull().takeIf {
        answers.size >
            before.pending
                .attempt(interaction)
                .answers.size
    }
}

internal fun Target.hasText(): Boolean =
    when (this) {
        is Target.Text -> true
        is Target.Message -> fragment.isNotEmpty()
        is Phrase -> true
        else -> parts().any { it.hasText() }
    }
