package studio.apps.chat.timeline

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.Typing
import studio.engine.world.Item
import studio.kernel.StoryDate
import studio.engine.query.Timeline as Frame

/** A selector frame exposes a fixed prefix over persistent engine items, never the unrevealed history. */
@Immutable
internal class RevealedRows(
    frame: Frame,
) {
    val items = frame.items

    /** Only a continuation by the same author can change the tail of an existing bubble. */
    fun row(index: Int): MessageRow {
        val item = items[index]
        val next = items.getOrNull(index.inc())
        val neighbour = if (item is Item.Bubble && (next as? Item.Bubble)?.from != item.from) null else next
        return MessageRow(index, item, items.getOrNull(index.dec()), neighbour, items.dayBreak(index))
    }
}

@Immutable
internal data class MessageRow(
    val index: Int,
    val item: Item,
    val previous: Item?,
    val next: Item?,
    val date: StoryDate?,
)

/** Only the two immutable values that can occupy the transient row. */
@Immutable
internal data class TimelineSlot(
    val typing: Typing?,
    val releasing: PersistentList<String>?,
)

/** One virtual typing slot, with no copies of the revealed engine prefix. */
@Immutable
internal class Stream(
    rows: RevealedRows,
    typing: Boolean,
    val earlier: String? = null,
) : AbstractList<Item?>() {
    private val source = rows.items
    override val size = if (typing) source.size.inc() else source.size

    override fun get(index: Int): Item? = if (index in indices && index == source.size) null else source[index]
}

internal enum class RowKind {
    BUBBLE,
    PILL,
    NARRATION,
    ACTION,
    PIN,
    CARD,
    DELETED,
    DATE,
    UNREAD,
    TYPING,
    MEDIA,
}

@Immutable
internal data class TimelineAnchor(
    val key: Long,
    val offsetPx: Int,
) {
    companion object {
        private const val BOTTOM = 0

        /** Resting at the newest edge is distinct from a partial scroll on the newest item. */
        fun fromViewport(
            key: Long,
            index: Int,
            offsetPx: Int,
        ): TimelineAnchor? = if (index == BOTTOM && offsetPx == BOTTOM) null else TimelineAnchor(key, offsetPx)
    }
}

internal data class TimelinePosition(
    val index: Int,
    val offsetPx: Int,
)

/** Reverse view of immutable rows. Engine streams share their prefix, ordinary lists freeze on entry. */
@Stable
internal class Timeline<R>(
    rows: List<R>,
    private val keyOf: (R) -> Long,
    private val kindOf: (R) -> RowKind,
) {
    private val rows: List<R> = if (rows is Stream) rows else rows.toPersistentList()
    val earlier = (rows as? Stream)?.earlier
    val size: Int get() = rows.size

    operator fun get(index: Int): R = rows[rows.lastIndex - index]

    fun key(index: Int): Long = keyOf(get(index))

    fun kind(index: Int): RowKind = kindOf(get(index))

    /** Only restoration or an explicit jump needs a search. Composition reads by index. */
    fun indexOf(key: Long): Int? {
        val index = rows.indexOfLast { keyOf(it) == key }
        return if (index < START) null else rows.lastIndex - index
    }

    /** Missing sequences must yield to the unread position, even when the stream is empty. */
    fun resolve(anchor: TimelineAnchor): TimelinePosition? {
        val index = indexOf(anchor.key) ?: return null
        return TimelinePosition(index, anchor.offsetPx.coerceAtLeast(START))
    }

    /** Return one measured viewport before and after the visible range without scanning older history. */
    fun window(
        visible: IntRange,
        viewportPx: Int,
        height: (Int) -> Int,
    ): IntRange {
        if (visible.isEmpty() || visible.first !in rows.indices || visible.last !in rows.indices) return IntRange.EMPTY
        val first = extend(visible.first, -STEP, viewportPx, height)
        val last = extend(visible.last, STEP, viewportPx, height)
        return first..last
    }

    private fun extend(
        start: Int,
        step: Int,
        viewportPx: Int,
        height: (Int) -> Int,
    ): Int {
        var remaining = viewportPx
        var edge = start
        while (remaining > START && edge + step in rows.indices) {
            edge += step
            remaining -= height(edge).coerceAtLeast(STEP)
        }
        return edge
    }

    private companion object {
        const val START = 0
        const val STEP = 1
    }
}
