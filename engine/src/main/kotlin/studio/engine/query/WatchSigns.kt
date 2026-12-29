package studio.engine.query

import studio.engine.director.Receipt
import studio.engine.director.eventContact
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.story.WatchWay

/**
 * A second device on her account has the player's message open. It stands until something else happens in that chat, so a
 * slow reader and a screen reader both find it. Whether she is there herself decides which of the two it is.
 */
internal fun Watching.sign(thread: ThreadId): Watch.Sign? {
    val peer = peer(thread) ?: return null
    val message = standing(thread) ?: return null
    if (!opened(thread, message)) return null
    val here = OpContext.InThread(thread)
    val herself = frame.director.presence[thread]?.online == true || frame.director.typing[here]?.contact == peer
    return if (herself) Watch.Sign.AGAIN else Watch.Sign.ALONE
}

/** Everything about a sign but its place at the end: the window shuts for every message at the same moment. */
private fun Watching.opened(
    thread: ThreadId,
    message: Item,
): Boolean {
    if (frame.status != SessionStatus.PLAYING) return false
    val peer = peer(thread) ?: return false
    return linked(thread, peer).any { it.openAt(now) && it.read(message) } && !gone(peer)
}

internal fun Watching.stays(
    thread: ThreadId,
    seq: Int,
): Boolean = row(thread, seq)?.let { sent(it) && opened(thread, it) } == true

private fun Watching.row(
    thread: ThreadId,
    seq: Int,
): Item? {
    val rows = frame.view.items(OpContext.InThread(thread))
    return rows.getOrNull(rows.binarySearchBy(seq) { it.seq })
}

/** Once her account has read a message, no later cut takes the tick back. Any other tick is the director's. */
internal fun Watching.receipt(
    thread: ThreadId,
    seq: Int,
): Receipt? {
    val message = row(thread, seq)?.takeIf { sent(it) }
    val early = message != null && peer(thread)?.let { peer -> linked(thread, peer).any { it.read(message) } } == true
    return if (early) Receipt.READ else frame.director.receipts[seq]
}

/** Walk only what the badge counts, from the newest back. Rows from before the game have no number above zero. */
internal fun Watching.openedElsewhere(thread: ThreadId): Int {
    val world = frame.view.raw
    val home = world.cast.threads.firstOrNull { it.id == thread }
    if (frame.status != SessionStatus.PLAYING || home?.kind?.acceptsNotices() != true) return NOBODY
    val devices = linked(thread, world.player)
    if (devices.isEmpty()) return NOBODY
    val rows = frame.view.items(OpContext.InThread(thread))
    val through = maxOf(frame.readThrough[thread] ?: NOBODY, NOBODY)
    return rows
        .asReversed()
        .asSequence()
        .takeWhile { it.seq > through }
        .count { item -> item.received(world.player) && devices.any { it.read(item) } }
}

private fun Item.received(player: ContactId): Boolean =
    when (this) {
        is Item.Bubble -> from != player
        is Item.Deleted -> from != player
        else -> false
    }

/** Only a second device shows itself. An app that may read, or the phone in another hand, leaves no trace here. */
private fun Watching.linked(
    thread: ThreadId,
    account: ContactId,
): List<Window> =
    rules.filter { it.way == WatchWay.LINKED && it.through == account && thread in it.threads }.map(::window)

/** The other person of a chat with a status line. Groups, SMS, archives and unknown numbers have none. */
private fun Watching.peer(thread: ThreadId): ContactId? {
    val cast = frame.view.raw.cast
    val members = cast.threads.firstOrNull { it.id == thread && it.kind == ThreadKind.CHAT }?.members ?: return null
    return members.singleOrNull { id -> cast.contacts.any { it.id == id && it.kind == ContactKind.PERSON } }
}

private fun Watching.sent(item: Item): Boolean =
    item is Item.Bubble && item.from == frame.view.raw.player && !item.meta.dated && item.seq > NOBODY

/** The player's message, if nothing has happened on the line since. The narrator is not on the line. */
private fun Watching.standing(thread: ThreadId): Item? {
    val rows = frame.view.items(OpContext.InThread(thread))
    for (index in rows.indices.reversed()) if (rows[index].onTheLine) return rows[index].takeIf { sent(it) }
    return null
}

private val Item.onTheLine: Boolean
    get() =
        when (this) {
            is Item.Bubble, is Item.Deleted -> true
            is Item.Pill -> event.kind.substringBefore('.') !in silent && event.kind !in alerts
            else -> false
        }

/** An account that is gone has no status line any more. */
private fun Watching.gone(peer: ContactId): Boolean =
    listOf("contact.gone", "presence.gone").flatMap(frame.view::pills).any {
        frame.view.raw.cast
            .eventContact(it.event) == peer
    }

private val silent = setOf("presence", "typing", "watch", "fact")
private val alerts = setOf("reminder", "app.notice", "banners")
private const val NOBODY = 0
