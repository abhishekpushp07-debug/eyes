package studio.engine.phone

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.social.Social
import studio.engine.world.Ctx
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.PhoneProfile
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

    /** How the phone in hand looks. The title's own look for a phone that has none, and for a title that is one phone. */
    internal fun profile(
        title: TitlePack,
        frame: SessionState,
    ): PhoneProfile {
        val hand = inHand(frame) ?: return title.manifest.phone
        return PhonesTable.TABLE
            .of(title)
            ?.device(hand.phone)
            ?.profile ?: title.manifest.phone
    }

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

    /**
     * The owner of the phone in hand, as far as the player knows him: himself, or somebody whose name he had seen before he
     * took it up, in this episode or in one of the [past]. Null for a stranger, and for a title that is one phone.
     * He is called what the phone before this one calls him: that is the name under which the player has seen him.
     */
    public fun ownerMet(
        title: TitlePack,
        frame: SessionState,
        past: Social.Past,
    ): Contact? {
        val hand = inHand(frame) ?: return null
        val owner = ownerMet(title, frame, past, hand.phone, hand.since) ?: return null
        val before = handAt(frame, hand.since.dec())?.phone?.takeIf { it != hand.phone } ?: return owner
        if (owner.kind == ContactKind.ME) return owner
        return title
            .on(before)
            .cast.contacts
            .first { it.id == owner.id }
    }

    /** The same for any [phone], also for one that only lies there. [until] is the first row that does not count. */
    internal fun ownerMet(
        title: TitlePack,
        frame: SessionState,
        past: Social.Past,
        phone: PhoneId,
        until: Int = frame.view.revealed.inc(),
    ): Contact? {
        val phones = PhonesTable.TABLE.of(title) ?: return null
        val owner = phones.device(phone)?.owner
        val who = title.cast.contacts.firstOrNull { it.id == owner } ?: return null

        fun met() =
            who.kind == ContactKind.PERSON &&
                (
                    frame.view.names(who.id, phones, until) ||
                        past.episodes.any { it.names(who.id, phones, it.revealed.inc()) }
                )
        return who.takeIf { it.kind == ContactKind.ME || met() }
    }

    /** What lay on the phone in hand when it was taken up. Empty when nothing came, and for a title that is one phone. */
    public fun meanwhile(frame: SessionState): Meanwhile = frame.meanwhile(inHand(frame)?.since ?: NO_ROW)

    /**
     * Whether a place lies on the phone in hand, or with [seq] what came there. Always for a title that is one phone.
     * The lists, counts and notices of the engine have asked already.
     */
    public fun holds(
        frame: SessionState,
        place: Ctx,
        seq: Int = frame.view.revealed,
    ): Boolean = frame.view.holds(place, seq)

    /**
     * For a phone that is not in hand it is what was unread when the player laid it down, never what came since. No
     * screen may ask for one: a number on a phone that lies elsewhere says that something waits there. It is meant for
     * tests and for the writer's own tools.
     */
    public fun unread(
        frame: SessionState,
        phone: PhoneId,
    ): Int = frame.unreadOn(phone)

    /** What the clock of the phone in hand shows. Rows that came to a phone while it lay away never set it. */
    public fun clock(frame: SessionState): StoryInstant? = frame.view.storyClock

    private const val NO_ROW = 0
}
