package studio.engine.session

import studio.kernel.ContactId
import studio.script.model.story.CallScript

/** One call at a time, read from what the player has already seen. It never knows who will pick up. */
public sealed interface CallState {
    public data object Idle : CallState

    public data class Dialing(
        val with: ContactId,
        val video: Boolean = false,
    ) : CallState

    public data class Ringing(
        val from: ContactId,
        val video: Boolean = false,
    ) : CallState

    /**
     * The time and the speaker as of the last spoken line. While that line lasts, [overMs] of the player's time, the clock on
     * the screen runs from [elapsedMs] to [reachesMs], so that it says the written length when the call ends.
     */
    public data class Connected(
        val with: ContactId,
        val elapsedMs: Long,
        val speaking: ContactId?,
        val reachesMs: Long = elapsedMs,
        val overMs: Long = 0,
    ) : CallState

    /** Held only for the moment in which a hand takes the phone from the ear. */
    public data class Ended(
        val with: ContactId,
        val durationSec: Int?,
        val note: String?,
    ) : CallState
}

public val SessionState.call: CallState get() = director.call

/** The script of the call on the screen, with the thread to focus. Null when the call has no words. */
public val SessionState.callScript: CallScript? get() = director.callScript
