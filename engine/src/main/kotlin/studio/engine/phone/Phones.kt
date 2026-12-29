package studio.engine.phone

import studio.engine.session.SessionState
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable

/** Which phone lies in the player's hand and who the player is there. It never knows a change that was not revealed yet. */
public object Phones {
    /**
     * [holder] is the person the player speaks as, the owner or somebody who holds the phone for him.
     * [since] is the row from which on it is so: every row before it belongs to the phone before.
     */
    public data class Hand(
        val phone: PhoneId,
        val holder: ContactId,
        val since: Int,
        val at: StoryInstant?,
    )

    /** Every phone of the title in its own order. Empty for a title that is one phone. */
    public fun all(title: TitlePack): List<Device> =
        PhonesTable.TABLE
            .of(title)
            ?.devices
            .orEmpty()

    /** Null for a title that is one phone. */
    public fun inHand(frame: SessionState): Hand? = handAt(frame, frame.view.revealed)

    /** Whose phone it was at that row, so that an old message still knows who the player was when he wrote it. */
    public fun handAt(
        frame: SessionState,
        seq: Int,
    ): Hand? {
        val first = frame.view.pack?.let(PhoneTurns.TABLE::of) ?: return null
        val row = minOf(seq, frame.view.revealed)
        return frame.view.raw.hands
            .lastOrNull { it.since <= row } ?: Hand(first.phone, first.holder, NO_ROW, null)
    }

    /** What lay on the phone in hand when it was taken up. Empty when nothing came, and for a title that is one phone. */
    public fun meanwhile(frame: SessionState): Meanwhile = frame.meanwhile(inHand(frame)?.since ?: NO_ROW)

    private const val NO_ROW = 0
}
