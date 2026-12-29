package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable
import studio.engine.save.SavedList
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
    ): Journal = if (before === after.world) this else append(input.asReference(before, after.world))
}

/** A successful selection is the option it chose or the thing it handed in, never the words of the original target. */
private fun Input.asReference(
    before: World,
    after: World,
): Input {
    val target =
        when (this) {
            is Input.Submit -> target
            is Input.Act -> target
            else -> return this
        }
    if (target.table() == null && !target.hasText()) return this
    val refused = if (this is Input.Submit) copy(target = before.refused(target)) else this
    return after.answerSince(before) ?: refused
}

private fun World.answerSince(before: World): Input? {
    for ((index, attempt) in pending.attempts) {
        val old = before.pending.attempt(index)
        val added = attempt.tried.firstOrNull { it !in old.tried } ?: continue
        return attempt.answer?.let { Input.Submit(index, it) } ?: Input.Choose(index, added)
    }
    return null
}

internal fun Target.hasText(): Boolean =
    when (this) {
        is Target.Text -> true
        is Target.Message -> fragment.isNotEmpty()
        is Phrase -> true
        is Target.Against -> false
        else -> parts().any { it.hasText() }
    }
