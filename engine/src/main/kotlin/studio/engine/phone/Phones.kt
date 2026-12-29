package studio.engine.phone

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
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
    public fun all(title: TitlePack): PersistentList<Device> =
        PhonesTable.TABLE
            .of(title)
            ?.devices
            .orEmpty()
            .toPersistentList()

    /** Null for a title that is one phone. */
    public fun inHand(frame: SessionState): Hand? = handAt(frame, frame.view.revealed)

    /**
     * Whose phone it was at that row, so that an old message still knows who the player was when he wrote it.
     * Only for rows of the running episode: every episode counts its rows from one, so an earlier one asks its own world.
     */
    public fun handAt(
        frame: SessionState,
        seq: Int,
    ): Hand? = handAt(frame.view, seq)

    /** The same for a row of [episode], which may be one of the finished ones from `TitleSession.pastEpisodes`. */
    internal fun handAt(
        episode: RevealedWorld,
        seq: Int,
    ): Hand? = episode.pack?.let { handAt(it, episode.raw, minOf(seq, episode.revealed)) }

    /** For the story itself, which knows rows that the player has not seen yet. */
    internal fun handAt(
        pack: EpisodePack,
        world: World,
        seq: Int,
    ): Hand? {
        val first = PhoneTurns.TABLE.of(pack) ?: return null
        return world.hands.lastOrNull { it.since <= seq } ?: Hand(first.phone, first.holder, NO_ROW, null)
    }

    /** Every phone the player held in [episode] so far, one after another. */
    internal fun hands(episode: RevealedWorld): List<Hand> {
        val first = episode.pack?.let(PhoneTurns.TABLE::of) ?: return emptyList()
        val later = episode.raw.hands.filter { it.since <= episode.revealed }
        return listOf(Hand(first.phone, first.holder, NO_ROW, null)) + later
    }

    /** How often that phone had been in the player's hand before. No row, so a line more in front changes nothing. */
    internal fun visit(
        episode: RevealedWorld,
        hand: Hand,
    ): Int = hands(episode).count { it.phone == hand.phone && it.since < hand.since }

    /** What lay on the phone in hand when it was taken up. Empty when nothing came, and for a title that is one phone. */
    public fun meanwhile(frame: SessionState): Meanwhile = frame.meanwhile(inHand(frame)?.since ?: NO_ROW)

    private const val NO_ROW = 0
}
