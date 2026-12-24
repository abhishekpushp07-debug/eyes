package studio.engine.query

import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.StoryDate

/** Only revealed fields belong in this projection, including for deletions and partial narration. */
internal sealed interface TimelineRow {
    val key: Long

    sealed interface Item : TimelineRow {
        val seq: Long
        override val key: Long get() = seq
    }

    data class BubbleRow(
        override val seq: Long,
        val senderId: ContactId,
        val body: String,
        val meta: MessageMeta,
        val run: SenderRun = SenderRun(),
    ) : Item {
        val outgoing: Boolean get() = meta.outgoing
    }

    data class PillRow(
        override val seq: Long,
        val kind: String,
        val rawText: String,
    ) : Item

    data class NarrationRow(
        override val seq: Long,
        val revealed: List<String>,
        val hasMore: Boolean,
    ) : Item

    data class ActionRow(
        override val seq: Long,
        val text: String,
    ) : Item

    data class PinDropRow(
        override val seq: Long,
        val pinId: PinId,
    ) : Item

    data class CardRow(
        override val seq: Long,
        val heading: String,
        val text: String,
    ) : Item

    data class DeletedRow(
        override val seq: Long,
        val outgoing: Boolean,
        val timeText: String,
    ) : Item

    // A history can occupy -entries.size through -1. Reserve a distant negative range
    // for day markers so neither those entries nor zero-based live sequences collide.
    data class DateRow(
        val date: StoryDate,
        val firstSeq: Long,
    ) : TimelineRow {
        override val key: Long get() = DAY_BASE + firstSeq

        private companion object {
            const val DAY_BASE = Long.MIN_VALUE / 2L
        }
    }

    data object UnreadRow : TimelineRow {
        private const val UNREAD = Long.MIN_VALUE
        override val key: Long = UNREAD
    }
}

internal enum class Receipt { SENT, DELIVERED, READ }

internal data class MessageMeta(
    val timeText: String,
    val outgoing: Boolean = false,
    val receipt: Receipt? = null,
    val forwarded: Boolean = false,
    val delayed: Boolean = false,
)

internal data class SenderRun(
    val first: Boolean = true,
    val last: Boolean = true,
    val showName: Boolean = false,
)

internal data class TimelineChange(
    val append: TimelineRow,
    val replaceTail: TimelineRow.BubbleRow? = null,
)

/** Single-writer callers apply the tail replacement and append together in their own snapshot. */
internal object TimelineRows {
    fun reveal(
        previous: TimelineRow?,
        next: TimelineRow,
        group: Boolean,
    ): TimelineChange {
        if (next !is TimelineRow.BubbleRow) return TimelineChange(next)
        val tail = previous as? TimelineRow.BubbleRow
        val same = tail?.senderId == next.senderId
        val run = SenderRun(first = !same, showName = group && !same)
        val update = if (same) tail.copy(run = tail.run.copy(last = false)) else null
        return TimelineChange(if (next.run == run) next else next.copy(run = run), update)
    }

    fun project(
        revealed: Iterable<TimelineRow>,
        group: Boolean,
    ): List<TimelineRow> =
        buildList {
            for (row in revealed) {
                val change = reveal(lastOrNull(), row, group)
                change.replaceTail?.let { set(lastIndex, it) }
                add(change.append)
            }
        }
}
