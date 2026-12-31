package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.Target
import studio.script.model.story.LedgerTable

/**
 * Who was told what, worked out from the frame. The player never sees a ledger: he sees his own messages, a label, a
 * register. Whoever draws one of these answers shows the thing it came from.
 */
public object Ledgers {
    /** [who] learned it with item [seq]; 0 is before this episode. Not for a screen: the player may not know that he does. */
    @Suppress("LongParameterList")
    public data class Knows(
        val fact: FactId,
        /** Equal marks were equal words. */
        val wording: String,
        val seq: Int,
        val by: ContactId?,
        val on: ThreadId?,
        /** The rule by which he read along, if nobody meant to tell him. */
        val watch: String?,
    )

    /** One message of the player's own that carried the fact. */
    public data class Version(
        val on: ThreadId,
        val seq: Int,
        val words: String,
    )

    /** The sentence that came back to him, and who said it. Null for [from] and [on] when it was at a door. */
    public data class Came(
        val from: ContactId?,
        val on: ThreadId?,
        val seq: Int,
        val words: String,
    )

    /** Whose copy was it? Nothing here says which of his messages fits, or whom he told. */
    public data class Leak(
        val question: Int,
        val came: Came,
        /** His own messages about the same thing, to lay the sentence on. */
        val mine: PersistentList<Version>,
        /** The people he knows, when the question asks for one of them. Empty when it asks for a message. */
        val faces: PersistentList<ContactId>,
    )

    /** Every stretch between two lines of a paper that stand under each other. Which one is empty is for him to see. */
    public data class Gaps(
        val question: Int,
        val paper: AssetId,
        val between: PersistentList<Target.Time>,
    )

    /** A register as it is written, from the top down. [columns] are the heads of all cells but the first. */
    public data class Page(
        val columns: PersistentList<String>,
        val lines: PersistentList<Line>,
    )

    public data class Line(
        val at: StoryInstant,
        val cells: PersistentList<Cell>,
    )

    /**
     * [words] is null where somebody signed whom he has not met: he cannot read that name yet. But he sees it is a hand,
     * and [hand] is the same wherever the same stranger signed this page.
     */
    public data class Cell(
        val words: String?,
        val hand: Int = 0,
    )

    public fun known(
        frame: SessionState,
        who: ContactId,
    ): PersistentList<Knows> = frame.ledger()?.known(who) ?: persistentListOf()

    /** What the player himself wrote about it, in the order in which he sent it. Nothing says which one matters. */
    public fun versions(
        frame: SessionState,
        fact: FactId,
    ): PersistentList<Version> = frame.ledger()?.versions(fact) ?: persistentListOf()

    /** What else he wrote about the same thing as in this [message] of his. Empty for a message of anybody else. */
    public fun others(
        frame: SessionState,
        message: Int,
    ): PersistentList<Version> = frame.ledger()?.others(message) ?: persistentListOf()

    /**
     * Everybody whom he had met when this evening began. A screen that shows faces or a [page] waits for it before it draws,
     * or whoever wrote to him only yesterday would be a stranger. It stays the same while a playback runs.
     */
    public suspend fun met(
        owner: TitleSession,
        frame: SessionState,
    ): PersistentSet<ContactId> = owner.met(frame)

    /**
     * Null while nobody asks. It stays the same while he walks through his conversations to look things up. Without [met]
     * it knows only the faces of this evening.
     */
    public fun leak(
        frame: SessionState,
        met: Set<ContactId> = persistentSetOf(),
    ): Leak? = frame.leak(met)

    /** "These are my words." [miss] hears of a message that is no answer at all. */
    public fun name(
        owner: TitleSession,
        frame: SessionState,
        mine: Version,
        miss: (SessionState) -> Unit,
    ): Boolean {
        val asked = frame.leak()?.takeIf { mine in it.mine } ?: return false
        return owner.submitAnswer(frame, Input.Submit(asked.question, mine.on, mine.seq), miss)
    }

    /** "It was you." [miss] hears of somebody who is no answer at all. */
    public fun name(
        owner: TitleSession,
        frame: SessionState,
        face: ContactId,
        miss: (SessionState) -> Unit,
    ): Boolean {
        val asked = frame.leak(owner.known(frame))?.takeIf { face in it.faces } ?: return false
        return owner.submitAnswer(frame, Input.Submit(asked.question, ContactTarget(face)), miss)
    }

    /** A register writes hours and no night. This says on which night each line lies, 0 for the first. */
    public fun nights(hours: List<StoryClock>): List<Int> = hours.nights()

    /** Null while nobody asks for an hour that nobody signed, and while the paper is not in his hands. */
    public fun gaps(
        owner: TitleSession,
        frame: SessionState,
    ): Gaps? = owner.gaps(frame)

    /** "Here nobody was." [miss] hears of a stretch that is no answer at all. */
    public fun name(
        owner: TitleSession,
        frame: SessionState,
        gap: Target.Time,
        miss: (SessionState) -> Unit,
    ): Boolean {
        val asked = owner.gaps(frame)?.takeIf { gap in it.between } ?: return false
        return owner.submitAnswer(frame, Input.Submit(asked.question, gap), miss)
    }

    /** The paper that hangs on a thing he keeps, once he can open it. [files] is the directory he sees. */
    public fun label(
        frame: SessionState,
        files: FileDirectory,
        pin: PinId,
    ): FileDef? {
        val labels =
            frame.view.pack
                ?.let(LedgerTable.TABLE::of)
                ?.labels ?: return null
        if (pin !in frame.visiblePins().held) return null
        val paper = labels.find { it.pin == pin } ?: return null
        return files.files.find { it.id == paper.file }
    }

    /**
     * What stands on [label]. A line that lies stands among the others and looks like them. Without [met] whoever has not
     * written this evening signs as a stranger.
     */
    public fun page(
        frame: SessionState,
        label: FileDef,
        met: Set<ContactId> = persistentSetOf(),
    ): Page? = frame.page(label, met)
}

/** The seam to the pack and the session, as in [Watch]. */
internal fun SessionState.ledger(): Ledger? = view.pack?.let(LedgerTable.TABLE::of)?.let { Ledger(this, it) }
