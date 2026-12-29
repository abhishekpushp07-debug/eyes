package studio.engine.query

import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.session.SessionState
import studio.kernel.ContactId
import studio.kernel.ThreadId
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
}

internal fun Watching.readersOf(thread: ThreadId): PersistentSet<ContactId> =
    windows(thread)
        .filter { it.openAt(now) }
        .map { it.rule.reader }
        .filterNot { member(it, thread) }
        .toPersistentSet()

/** The seam to the pack and the session. A title without watchers costs one look. */
internal fun SessionState.watching(): Watching? {
    val rules = view.pack?.let(WatchTable.TABLE::of)?.rules ?: return null
    return story()?.let { Watching(this, rules, it) }
}

/** The session's story index of S02 goes here as soon as a frame carries it. */
internal fun SessionState.story(): StoryTrail? = null
