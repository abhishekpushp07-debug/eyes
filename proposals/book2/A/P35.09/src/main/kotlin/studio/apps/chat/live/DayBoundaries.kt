package studio.apps.chat.live

import studio.apps.chat.thread.unreadAfter
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId

/** A new ordinary visit uses a single revealed snapshot. Keep its divider until departure. */
internal object DayBoundaries {
    data class Position(val episode: Int, val seq: Long) : Comparable<Position> {
        constructor(episode: Int, seq: Int) : this(episode, seq.toLong())

        override fun compareTo(other: Position): Int =
            if (episode == other.episode) seq.compareTo(other.seq) else episode.compareTo(other.episode)
    }

    /** Preserve the immutable selector payload, including historical membership lines. */
    data class Item<T>(
        val thread: ThreadId,
        val key: Position,
        val date: StoryDate,
        val payload: T,
        val countsAsUnread: Boolean = false,
    )

    data class Divider(val before: Position, val count: Int)

    data class Opening<T>(
        val items: List<Item<T>>,
        val dayStarts: Set<Position>,
        val unread: Divider?,
        val atEnd: Boolean,
        val memberCount: Int,
    )

    /** Use the item's date at a day start, then the divider, then the original item. */
    fun <T> open(
        episode: Int,
        thread: ThreadId,
        members: Map<ThreadId, List<ContactId>>,
        revealed: Iterable<Item<T>>,
        through: Position? = null,
        allUnreadFit: Boolean = false,
    ): Opening<T>? {
        val count = members[thread]?.size ?: return null
        if (episode <= 0 || (through != null && through.episode !in 1..episode)) return null
        // P16.16 takes Ints. Compare one-based snapshot slots without narrowing any Long sequence.
        val incoming = mutableListOf<Int>()
        var readSlot = 0
        val items = buildList { addAll(revealed) }
        val days = buildSet {
            var previous: Item<T>? = null
            for ((index, item) in items.withIndex()) {
                val key = item.key
                if (item.thread != thread || key.episode !in 1..episode) return null
                if (previous != null && previous.key >= key) return null
                if (previous?.date != item.date) add(key)
                if (through != null && key <= through) readSlot = index + 1
                if (key.episode == episode && key.seq > 0 && item.countsAsUnread) incoming.add(index + 1)
                previous = item
            }
        }
        val unread = unreadAfter(incoming, readSlot)?.let {
            Divider(items[Math.toIntExact(it.first) - 1].key, it.count)
        }
        return Opening(items, days, unread, unread == null || allUnreadFit, count)
    }

    /** One selector summary per active thread and episode. An omitted preview preserves the last visible one. */
    data class Activity(val key: Position, val time: StoryInstant?, val preview: String?)
    data class Entry(val thread: ThreadId, val latest: Activity? = null)

    /** Only summaries are needed here. Rebuild history lazily when a thread opens. */
    fun inbox(episode: Int, visible: List<ThreadId>, summaries: Iterable<Entry>): List<Entry>? {
        if (episode <= 0) return null
        val rows = visible.associateWithTo(linkedMapOf()) { Entry(it) }
        if (rows.size != visible.size) return null
        for ((thread, activity) in summaries.sortedBy { it.latest?.key }) {
            val row = rows[thread] ?: return null
            if (activity == null) continue
            if (activity.key.episode !in 1..episode || row.latest?.key == activity.key) return null
            val latest = if (activity.preview == null) {
                activity.copy(preview = row.latest?.preview, time = activity.time ?: row.latest?.time)
            } else {
                activity
            }
            rows[thread] = Entry(thread, latest)
        }
        return buildList { addAll(rows.values.sortedByDescending { it.latest?.key }) }
    }
}
