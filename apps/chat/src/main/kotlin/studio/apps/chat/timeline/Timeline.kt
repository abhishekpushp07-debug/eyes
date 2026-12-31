package studio.apps.chat.timeline

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.Typing
import studio.engine.query.CaseFile
import studio.engine.session.HistoryItem
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.engine.query.Timeline as Frame

private const val START = 0
private const val TYPING = Long.MIN_VALUE + 1
private const val RELEASING = Long.MIN_VALUE

// Outside the Int range used for saved scroll targets and the two Long.MIN_VALUE typing slots.
private val HistoryItem.key: Long get() = Int.MIN_VALUE.toLong() - seq

/** Only the current episode participates in actions, announcements and read tracking. */
@Immutable
internal class RevealedRows(
    frame: Frame,
    val earlier: List<HistoryItem> = emptyList(),
    private val edits: Map<Int, StoryInstant?> = emptyMap(),
    private val said: Map<Int, CaseFile.Suspicion> = emptyMap(),
    private val echoes: CaseFile.Echoes? = null,
) {
    val items = frame.items

    /** The messages of this episode that say something else now. */
    val edited: Set<Int> get() = edits.keys

    fun edit(item: Item): Reworded? = if (item.seq in edits) Reworded(edits[item.seq]) else null

    /** What he had said before of the one whom this message of tonight names. */
    fun said(seq: Int): CaseFile.Suspicion? = said[seq]

    // Keep the one title seed prefix before the completed episodes and the active reveal.
    private val seeds = if (earlier.isEmpty()) START else items.binarySearchBy(START) { it.seq }.inv()
    val size = items.size + earlier.size

    fun historyAt(index: Int): HistoryItem? = earlier.getOrNull(index - seeds)

    operator fun get(index: Int): Item =
        when {
            index < seeds -> items[index]
            index < seeds + earlier.size -> earlier[index - seeds].item
            else -> items[index - earlier.size]
        }

    private fun dateAt(index: Int): StoryDate? {
        if (earlier.isEmpty()) return items.dayBreak(index)
        val previous = if (index > START) get(index.dec()).at?.date else null
        return get(index).at?.date?.takeUnless { it == previous }
    }

    /** Only a continuation by the same author can change the tail of an existing bubble. */
    fun row(index: Int): MessageRow {
        val item = get(index)
        val episode = historyAt(index)?.episode
        val previous = neighbour(index.dec(), episode)
        val next = neighbour(index.inc(), episode)
        val neighbour = if (item is Item.Bubble && (next as? Item.Bubble)?.from != item.from) null else next
        val edit = if (episode == null) edit(item) else null
        val said = if (episode == null) said(item.seq) else echoes?.before(episode, item.seq)
        return MessageRow(index, item, previous, neighbour, dateAt(index), edit, said)
    }

    private fun neighbour(
        index: Int,
        episode: Int?,
    ): Item? = if (index in START until size && historyAt(index)?.episode == episode) get(index) else null

    fun dateFor(key: Long): StoryDate? {
        if (key < Int.MIN_VALUE) {
            val index = earlier.binarySearchBy(Int.MIN_VALUE.toLong() - key) { it.seq.toLong() }
            return earlier
                .getOrNull(index)
                ?.item
                ?.at
                ?.date
        }
        return items.getOrNull(items.binarySearchBy(key) { it.seq.toLong() })?.at?.date
    }
}

@Immutable
@Suppress("LongParameterList") // One row with all that is drawn of it.
internal data class MessageRow(
    val index: Int,
    val item: Item,
    val previous: Item?,
    val next: Item?,
    val date: StoryDate?,
    val edit: Reworded? = null,
    val said: CaseFile.Suspicion? = null,
) {
    val first get() = differentSender(previous)
    val last get() = differentSender(next)

    fun outgoing(player: ContactId): Boolean = ((item as? Item.Bubble)?.from ?: (item as? Item.Deleted)?.from) == player

    private fun differentSender(neighbour: Item?): Boolean =
        item !is Item.Bubble || (neighbour as? Item.Bubble)?.from != item.from
}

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
    private val source = rows
    override val size = if (typing) source.size.inc() else source.size

    fun historyKey(index: Int): Long? = source.historyAt(index)?.key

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
    private val stream = rows as? Stream
    val earlier = stream?.earlier
    val size: Int get() = rows.size

    operator fun get(index: Int): R = rows[rows.lastIndex - index]

    fun key(index: Int): Long = stream?.historyKey(rows.lastIndex - index) ?: keyOf(get(index))

    fun kind(index: Int): RowKind = kindOf(get(index))

    /** Only restoration or an explicit jump needs a search. Composition reads by index. */
    fun indexOf(key: Long): Int? = rows.indices.firstOrNull { key(it) == key }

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
        const val STEP = 1
    }
}

internal fun RevealedRows.stream(
    dots: Boolean,
    narrating: Boolean,
    earlierLabel: String?,
): Timeline<Item?> {
    val stream = Stream(this, dots || narrating, earlierLabel)
    val slot = if (narrating) RELEASING else TYPING
    val type = if (narrating) RowKind.NARRATION else RowKind.TYPING
    return Timeline(stream, { it?.seq?.toLong() ?: slot }, { kind(it, type) })
}

private fun kind(
    item: Item?,
    slot: RowKind,
): RowKind =
    when (item) {
        null -> slot
        is Item.Bubble -> if (item.body is Body.Text) RowKind.BUBBLE else RowKind.MEDIA
        is Item.Narration -> RowKind.NARRATION
        is Item.PlayerAction -> RowKind.ACTION
        is Item.PinDrop -> RowKind.PIN
        is Item.CardEarned -> RowKind.CARD
        is Item.Deleted -> RowKind.DELETED
        is Item.Pill, is Item.SceneHeader -> RowKind.PILL
    }
