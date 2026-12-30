package studio.engine.phone

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.query.incomingMessages
import studio.engine.session.SessionState
import studio.engine.world.Cursor
import studio.engine.world.Item
import studio.engine.world.World
import studio.engine.world.append
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

/** What reached a phone, or was sent from it, before it was taken up. [conversations] has the newest one first. */
public data class Meanwhile(
    val rows: Int,
    val conversations: PersistentList<Waiting>,
) {
    /** A conversation with messages that nobody has read yet. */
    public data class Waiting(
        val thread: ThreadId,
        val unread: Int,
        val newest: Item,
    )
}

/** The row takes its place and its own minute. The story stays at the minute at which the phone was taken up. */
internal fun World.appendAway(
    item: Item,
    next: Cursor,
): World = append(item, next).copy(clock = clock, away = away.adding(item.seq))

internal fun World.cameAway(seq: Int): Boolean = away.binarySearch(seq) >= FIRST

/** Only what was shown and only on the phone in hand. A message that was read no longer waits. */
internal fun SessionState.meanwhile(since: Int): Meanwhile {
    val rows = view.raw.away.filterTo(HashSet()) { it in since..view.revealed }
    if (rows.isEmpty()) return Meanwhile(FIRST, persistentListOf())
    val places =
        view.raw.threads.keys
            .map { OpContext.InThread(it) } + view.raw.timelines.keys
    val waiting =
        view.unreadAway(since, readThrough).map { (thread, unread) ->
            Meanwhile.Waiting(thread, unread.size, unread.last())
        }
    return Meanwhile(
        rows = places.sumOf { place -> view.items(place).count { it.seq in rows } },
        conversations = waiting.sortedByDescending { it.newest.seq }.toPersistentList(),
    )
}

/** The messages of others that came from [since] on and lie behind no read mark. */
internal fun RevealedWorld.unreadAway(
    since: Int,
    read: Map<ThreadId, Int>,
): Map<ThreadId, List<Item>> =
    buildMap {
        for ((thread, incoming) in incomingMessages()) {
            val from = maxOf(since, (read[thread] ?: FIRST).inc())
            val unread = incoming.filterTo(HashSet()) { it >= from && raw.cameAway(it) }
            if (unread.isNotEmpty()) put(thread, items(OpContext.InThread(thread)).filter { it.seq in unread })
        }
    }

private const val FIRST = 0
