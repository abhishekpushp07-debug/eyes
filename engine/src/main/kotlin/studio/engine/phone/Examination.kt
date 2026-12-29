package studio.engine.phone

import kotlinx.collections.immutable.PersistentList
import studio.kernel.StoryInstant
import studio.script.model.story.Exam

/** Somebody else's phone on the player's table. Its clock walks on only while he looks, so nobody is hurried. */
@Suppress("LongParameterList") // One flat value that the strip, the lock and the custody page read whole.
public data class Examination(
    val exam: Exam,
    val since: StoryInstant,
    /** Story minutes in the purse at this player's pace. Null: the phone stays as long as the story leaves it here. */
    val given: Int?,
    val spent: Int,
    /** Every first look, in order. A look that costs more than is left was still a look. */
    val looks: PersistentList<LookEntry>,
    val locked: Boolean,
) {
    public val left: Int? get() = given?.let { (it - spent).coerceAtLeast(NOTHING) }

    /** What is open may be read to its end. Nothing new opens. */
    public val over: Boolean get() = left == NOTHING

    /** The clock of the phone on the table. */
    public val now: StoryInstant get() = since + spent.toLong()

    private companion object {
        const val NOTHING = 0
    }
}
