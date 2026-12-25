package studio.ui.phone.notify

import studio.engine.director.Notice
import studio.engine.director.RevealedWorld
import studio.engine.query.MediaPreview
import studio.engine.query.mediaPreview
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

/** Keep this projection for the lifetime of the revealed prefix, including focus and typing changes. */
internal class NoticePrefix(
    private val view: RevealedWorld,
    private val threads: List<ThreadReadState>,
    val passive: List<Arrival<NoticeTarget>>,
    val batches: Set<Int>,
    private val history: (OpContext.InThread) -> List<Item> = view::items,
) {
    val through: Int get() = view.revealed

    /** A director can request attention before delivery. Never inspect beyond the paired prefix. */
    fun item(notice: Notice): Item? {
        val thread = notice.context as? OpContext.InThread ?: return null
        val seq = notice.seq ?: return null
        if (seq > through || notice.part != FIRST) return null
        val items = history(thread)
        val item = items.getOrNull(items.binarySearchBy(seq) { it.seq }) ?: return null
        if (item is Item.Bubble && item.from != notice.sender) return null
        if (item is Item.Deleted && item.from != notice.sender) return null
        return item
    }

    fun media(
        notice: Notice,
        item: Item?,
        words: Lexicon,
    ): MediaPreview? {
        if (item == null || item is Item.Deleted) return null
        val thread = notice.context as? OpContext.InThread ?: return null
        return view.mediaPreview(thread.id, item, words)
    }

    fun card(notice: Notice): Item.CardEarned? {
        val seq = notice.seq ?: return null
        if (seq > through || notice.part != FIRST) return null
        val rows = view.items(notice.context)
        return rows.getOrNull(rows.binarySearchBy(seq) { it.seq }) as? Item.CardEarned
    }

    fun call(
        notice: Notice,
        original: Arrival<NoticeTarget>,
        words: Lexicon,
    ): Arrival<NoticeTarget> {
        val thread = notice.context as? OpContext.InThread ?: return original
        val seq = notice.seq ?: return original
        if (seq > through) return original
        val items = view.items(thread)
        val pill = items.getOrNull(items.binarySearchBy(seq) { it.seq }) as? Item.Pill ?: return original
        val call = pill.callRow(thread.id, original.sender) ?: return original
        return original.copy(preview = checkNotNull(call.pill(thread.id, words)), glyph = pill.event.kind)
    }

    fun badges(marks: Map<ThreadId, Long>): BadgeCounts = Badges.fromPrefix(threads, marks)
}

private const val FIRST = 0
