package studio.ui.phone.phone

import androidx.compose.runtime.Immutable
import studio.kernel.StoryInstant
import studio.ui.phone.shell.PhoneLook

private const val START = 0L
private const val WHOLE = 1f

internal fun handOverMs(
    changesBefore: Int,
    reduced: Boolean,
): Long =
    when {
        reduced -> START
        changesBefore < HandOverTokens.TOLD_IN_FULL -> HandOverTokens.WHOLE_MS
        else -> HandOverTokens.BRIEF_MS
    }

/** One phone in the player's hand. [row] is where its turn began, so two turns of the same phone stay two. */
@Immutable
internal data class PhoneTurn(
    val row: Int,
    val look: PhoneLook,
    val hour: StoryInstant?,
)

/**
 * [turn] is the phone the story gave the player, from the first moment of the change on. [from] is only the picture of the
 * one laid down. So nothing that cuts the picture short can lead back to the old phone.
 */
@Immutable
internal data class HandOverState(
    val turn: PhoneTurn,
    val from: PhoneTurn? = null,
    val totalMs: Long = START,
    val elapsedMs: Long = START,
) {
    /** The place on the full timeline, whatever the pace. */
    val atMs: Long
        get() =
            if (from == null || totalMs == START) {
                HandOverTokens.WHOLE_MS
            } else {
                elapsedMs * HandOverTokens.WHOLE_MS / totalMs
            }
    val moment: HandOverMoment get() = HandOverMoment.entries.first { atMs < it.untilMs }
    val moving: Boolean get() = moment != HandOverMoment.HELD

    fun follow(
        next: PhoneTurn,
        totalMs: Long,
    ): HandOverState =
        when {
            next == turn -> this

            // The clock of the phone in hand goes on. A change overtaken in the dark simply brings the later phone.
            next.row == turn.row || (moving && moment <= HandOverMoment.DARK) -> copy(turn = next)

            else -> HandOverState(next, turn, totalMs)
        }

    /** Only drawn time counts: a phone in a pocket has shown nothing. */
    fun seen(frameMs: Long): HandOverState {
        val drawn = frameMs.coerceIn(START, HandOverTokens.LONGEST_FRAME_MS)
        return copy(elapsedMs = (elapsedMs + drawn).coerceAtMost(totalMs))
    }

    /** A clock that goes back is seen at the old hour first and then runs. One that goes on is simply there. */
    fun hour(turned: Float): StoryInstant? {
        val hour = turn.hour ?: return null
        val back = (from?.hour ?: hour) - hour
        return hour + (back.coerceAtLeast(START) * (WHOLE - turned)).toLong()
    }
}

/** What the eye sees at one time of the change, each value from 0 to 1. Closed in time: any frame can be drawn alone. */
@Immutable
internal class HandOverFrame(
    private val atMs: Long,
) {
    operator fun get(part: HandOverPart): Float {
        val span = part.toMs - part.fromMs
        return part.easing.transform((atMs - part.fromMs).coerceIn(START, span) / span.toFloat())
    }
}
