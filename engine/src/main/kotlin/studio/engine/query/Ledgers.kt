package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.session.SessionState
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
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

    /** The same words stand at [here] in one sentence and at [there] in the other, cut at whole words. */
    public data class Shared(
        val here: IntRange,
        val there: IntRange,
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

    /** What two sentences have in common, longest run first. */
    public fun shared(
        here: String,
        there: String,
    ): PersistentList<Shared> = sharedWords(here, there)
}

/** The seam to the pack and the session, as in [Watch]. */
internal fun SessionState.ledger(): Ledger? {
    val table = view.pack?.let(LedgerTable.TABLE::of) ?: return null
    return story()?.let { Ledger(this, table, it) }
}
