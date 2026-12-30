package studio.engine.session

import studio.engine.director.DirectorMode
import studio.engine.director.NoticeKind
import studio.engine.director.lineTo
import studio.engine.phone.Phones
import studio.engine.world.Ctx
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.script.model.ContactKind
import studio.script.model.story.CallReel
import studio.script.model.story.CallScript
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmTable

/** One call at a time, read from what the player has already seen. It never knows who will pick up. */
public sealed interface CallState {
    public data object Idle : CallState

    public data class Dialing(
        val with: ContactId,
        val video: Boolean = false,
    ) : CallState

    /** [answers]: he can take it. False for a ring that only stops, so that no hand waits for a voice that never comes. */
    public data class Ringing(
        val from: ContactId,
        val video: Boolean = false,
        val answers: Boolean = true,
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

/** The person at the other end, while the phone rings or is open. */
internal val CallState.live: ContactId?
    get() =
        when (this) {
            is CallState.Ringing -> from
            is CallState.Dialing -> with
            is CallState.Connected -> with
            is CallState.Ended, CallState.Idle -> null
        }

public val SessionState.call: CallState get() = director.call

/** The script of the call on the screen, with the thread to focus. Null when the call has no words. */
public val SessionState.callScript: CallScript? get() = director.callScript

/** Where in [callReel] the call is: the piece that began last. It moves the same way whether anybody sees the film or not. */
public val SessionState.callPiece: Int? get() = director.callPiece

/** The film of the call on the screen. Null when nobody has filmed it. */
public fun SessionState.callReel(): CallReel? {
    val call = callScript?.takeIf { it.video != null } ?: return null
    val me =
        view.raw.cast.contacts
            .firstOrNull { it.kind == ContactKind.ME } ?: return null
    return view.pack?.let { CallReel(it, call, me.id) }
}

/** The measures of a clip of this episode. Null when the pack does not know it. */
public fun SessionState.film(clip: AssetId): FilmDef? = view.pack?.let(FilmTable.TABLE::of)?.get(clip)

/**
 * Focus this to take the call on the screen or to come back to it. While no call is on the screen it is the line that the
 * story waits for: the player calls there himself. Null when the phone has nothing to do with what happens.
 */
public val SessionState.callLine: Ctx?
    get() =
        call.live?.let { view.raw.cast.lineTo(it, Phones.inHand(this)?.phone) }
            ?: director
                .takeIf { it.mode == DirectorMode.WAITING_FOCUS }
                ?.notices
                ?.lastOrNull()
                ?.takeIf { it.kind == NoticeKind.CALL && it.seq == null }
                ?.context

/** Who is at the other end of [callLine]: the one who rings or talks, or the one the story waits for him to call. */
public val SessionState.callWith: ContactId?
    get() =
        call.live ?: callLine?.let { line ->
            val phone = Phones.inHand(this)?.phone
            val cast = view.raw.cast
            cast.contacts.firstOrNull { cast.lineTo(it.id, phone) == line }?.id
        }
