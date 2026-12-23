package studio.apps.chat.timeline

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

internal data class TimelineAnchor(
    val key: Long,
    val offsetPx: Int,
)

internal data class TimelinePosition(
    val index: Int,
    val offsetPx: Int,
)

/** Reverse view over the owner's chronological snapshot. Appending never copies the backing items. */
internal class Timeline<R>(
    private val rows: List<R>,
    private val keyOf: (R) -> Long,
    private val kindOf: (R) -> RowKind,
) {
    val size: Int get() = rows.size

    operator fun get(index: Int): R = rows[rows.lastIndex - index]

    fun key(index: Int): Long = keyOf(get(index))

    fun kind(index: Int): RowKind = kindOf(get(index))

    /** Only restoration or an explicit jump needs a search. Composition reads by index. */
    fun indexOf(key: Long): Int? {
        val index = rows.indexOfLast { keyOf(it) == key }
        return if (index < START) null else rows.lastIndex - index
    }

    /** Null is the bottom sentinel, deliberately distinct from a partially scrolled newest item. */
    fun anchor(position: TimelinePosition): TimelineAnchor? {
        if (position.index !in rows.indices || position == bottom) return null
        return TimelineAnchor(key(position.index), position.offsetPx)
    }

    fun restore(anchor: TimelineAnchor?): TimelinePosition {
        val index = anchor?.let { indexOf(it.key) } ?: return bottom
        return TimelinePosition(index, anchor.offsetPx)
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
        val bottom = TimelinePosition(START, START)
    }
}
