package studio.engine.query

import studio.engine.director.Notice
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId

private const val NOTHING = 0
private const val SINGLE = 1

/** The story goes on in [thread], but no message is on its way: it is his turn, or something happens before his eyes. */
public fun SessionState.waitsIn(thread: ThreadId): Boolean = brings(thread) == false

/** The number on an app: what is unread in its conversations, and one for each that waits for him. */
public fun SessionState.badge(threads: Iterable<ThreadId>): Int =
    threads.sumOf { unreadCount(it) + if (waitsIn(it)) SINGLE else NOTHING }

/** Whether the notice that calls into [thread] brings a message. Null while none does. */
internal fun SessionState.brings(thread: ThreadId): Boolean? =
    director
        .waitingIn(thread)
        ?.takeIf {
            view.raw.cast.threads
                .any { it.id == thread && it.kind.acceptsNotices() }
        }?.let { view.brings(thread, it) }

/** Asks only who wrote it. What it says stays unread until it is shown. */
internal fun RevealedWorld.brings(
    thread: ThreadId,
    notice: Notice,
): Boolean {
    val seq = notice.seq ?: return false
    val items = raw.threads[thread]?.items ?: return false
    return items.getOrNull(items.binarySearchBy(seq) { it.seq })?.receivedBy(raw.player) == true
}

/** Only what somebody else wrote can be unread. */
internal fun Item.receivedBy(player: ContactId): Boolean =
    when (this) {
        is Item.Bubble -> from != player
        is Item.Deleted -> from != player
        else -> false
    }
