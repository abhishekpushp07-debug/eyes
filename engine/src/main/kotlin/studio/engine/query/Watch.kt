package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.director.ItemsPrefix
import studio.engine.director.Receipt
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Target
import studio.script.model.story.WatchTable

/**
 * Who reads along, and what the phone in the player's hand would show of it. Every answer is worked out from the frame:
 * nothing is stored, nothing is scripted, and nothing that has not been revealed can change it.
 */
public object Watch {
    /** The people who read [thread] at this moment without being in it. For the engine's own use, never for a screen. */
    public fun readersOf(
        frame: SessionState,
        thread: ThreadId,
    ): PersistentSet<ContactId> = frame.watching()?.readersOf(thread) ?: persistentSetOf()

    /** What stands beside the name: a second "online" while she is there herself, or "online" although she is away. */
    public enum class Sign { AGAIN, ALONE }

    public fun sign(
        frame: SessionState,
        thread: ThreadId,
    ): Sign? = frame.watching()?.sign(thread)

    /** Whether the sign of [message] could still stand when something has come after it. A screen lets it stay a moment. */
    public fun stays(
        frame: SessionState,
        thread: ThreadId,
        message: Int,
    ): Boolean = frame.watching()?.stays(thread, message) == true

    /** How many of the unread messages another device on the player's own account has opened. Never more than unread. */
    public fun openedElsewhere(
        frame: SessionState,
        thread: ThreadId,
    ): Int = frame.watching()?.openedElsewhere(thread) ?: NONE

    /** The tick of one message as the player sees it: read as soon as anybody has opened it on her account. */
    public fun receipt(
        frame: SessionState,
        thread: ThreadId,
        seq: Int,
    ): Receipt? {
        val watching = frame.watching() ?: return frame.director.receipts[seq]
        return watching.receipt(thread, seq)
    }

    /**
     * A conversation the way somebody else saw it in one [episode]: `seq in seen` says whether he had that row before his eyes.
     * The row that gives him away is on the screen by now, so the page may say whose eyes these are.
     */
    public class Seen internal constructor(
        public val episode: Int,
        public val thread: ThreadId,
        public val reader: ContactId,
        private val rows: ItemsPrefix,
        private val read: (Item) -> Boolean,
    ) {
        /** The minute of the last message that he read. Null when he read none in this episode. */
        public val until: StoryInstant? get() = rows.lastOrNull { it is Item.Bubble && read(it) }?.at

        /** Every row on the screen, read or not. */
        public val total: Int get() = rows.size

        public operator fun contains(seq: Int): Boolean {
            val row = rows.getOrNull(rows.binarySearchBy(seq) { it.seq }) ?: return false
            return read(row)
        }
    }

    /** What the row [pill] gives away once it is on the screen. Null for any other row and for every earlier frame. */
    public fun seen(
        frame: SessionState,
        pill: Int,
    ): Seen? = frame.watching()?.seen(pill)

    /**
     * The same eyes in each earlier episode that still stands in the chat, oldest first, with the windows he had then. Whoever
     * can scroll up later has read those rows too. Empty once [frame] belongs to a run that is over.
     */
    public suspend fun before(
        owner: TitleSession,
        frame: SessionState,
        pill: Int,
    ): PersistentList<Seen> = frame.watching()?.before(owner, pill) ?: persistentListOf()

    /** One row on the page of devices. Nothing in it says whether it is the player's own. */
    @Suppress("LongParameterList")
    public data class Device(
        val name: String,
        val place: String?,
        /** The story minute at which it was last in use. */
        val active: StoryInstant?,
        /** An app that was allowed to read, not a device. */
        val app: Boolean,
        val open: Boolean,
        /** The option of the question on the screen that shuts this row, while there is one. */
        val answer: Int?,
    )

    /** Where the player's own account is open, in the order it was opened. A row that was shut stays. */
    public fun devices(frame: SessionState): PersistentList<Device> = frame.watching()?.devices() ?: persistentListOf()

    /**
     * Whether the page of devices can take every answer that is left: each shuts one row of its own, at most one shuts nothing.
     * Otherwise the question belongs on a card, because the page would keep an answer from him.
     */
    public fun answeredByDevices(frame: SessionState): Boolean = frame.watching()?.answeredByDevices() == true

    /** What the player is about to say and where he can say it, in the writer's order. Nothing marks one of the ways. */
    public data class Channel(
        val question: Int,
        val words: String,
        /** A [Target.Thread] to write in, or a person to tell it to. */
        val ways: PersistentList<Target>,
    )

    /** Null while nothing is asked. */
    public fun channel(frame: SessionState): Channel? = frame.channel()

    /** Every way on the sheet can be taken. Anything else changes nothing and counts as nothing. */
    public fun send(
        owner: TitleSession,
        frame: SessionState,
        way: Target,
    ): Boolean {
        val asked = channel(frame)?.takeIf { way in it.ways } ?: return false
        return owner.submitAnswer(frame, Input.Submit(asked.question, way)) {}
    }

    /** Words that the player has sent to [thread] and that have not left the composer there yet. */
    public data class OnTheWay(
        val thread: ThreadId,
        val words: String,
    )

    /** From the chosen way until its message stands in the conversation. Nobody has to press Send twice. */
    public fun onTheWay(frame: SessionState): OnTheWay? = frame.onTheWay()

    private const val NONE = 0
}

internal fun Watching.readersOf(thread: ThreadId): PersistentSet<ContactId> =
    windows(thread)
        .filter { it.openAt(now) }
        .map { it.rule.reader }
        .filterNot { member(it, thread) }
        .toPersistentSet()

/** The seam to the pack and the session. A title without watchers costs one look. */
internal fun SessionState.watching(): Watching? = view.pack?.let(WatchTable.TABLE::of)?.let { Watching(this, it.rules) }
