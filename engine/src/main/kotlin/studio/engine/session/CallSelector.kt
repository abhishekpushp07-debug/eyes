package studio.engine.session

import studio.kernel.ContactId

/** One call at a time, read from what the player has already seen. It never knows who will pick up. */
public sealed interface CallState {
    public data object Idle : CallState

    public data class Dialing(
        val with: ContactId,
    ) : CallState

    public data class Ringing(
        val from: ContactId,
    ) : CallState

    /** The time and the speaker as of the last spoken line. The screen lets the clock run between two of them. */
    public data class Connected(
        val with: ContactId,
        val elapsedMs: Long,
        val speaking: ContactId?,
    ) : CallState

    /** Held only for the moment in which a hand takes the phone from the ear. */
    public data class Ended(
        val with: ContactId,
        val durationSec: Int?,
        val note: String?,
    ) : CallState
}

public val SessionState.call: CallState get() = director.call
