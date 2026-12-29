package studio.apps.ledger.page

import studio.apps.ledger.book.NotebookMemory.Page
import studio.apps.ledger.book.SignedNotebook

/** One focused publication. A second selection, even of the same page, retires the first layout. */
internal class CommittedLongPage(
    private val book: SignedNotebook,
    private val current: () -> Boolean,
) {
    /** A draw or speech callback may have captured this handle before the visit ended. */
    class Cell(
        private val measured: PageBox,
        private val words: List<String>,
        private val visible: () -> Boolean,
    ) {
        val box: PageBox? get() = if (visible()) measured else null
        val text: String? get() = box?.content(words)
    }

    fun interface Painter {
        fun draw(box: PageBox, topPx: Int, text: String)
    }

    class Sheet(
        private val boxes: List<PageBox>,
        private val words: List<String>,
        private val height: Int,
        private val row: Int,
        private val visible: () -> Boolean,
    ) {
        val size get() = if (visible()) boxes.size else 0
        private val end = ((boxes.lastOrNull()?.line ?: -1) + 1L) * row

        operator fun get(index: Int): Cell? {
            if (!visible()) return null
            val box = boxes.getOrNull(index) ?: return null
            return Cell(box, words, visible)
        }

        /** Invoke at frame time. A paint callback can synchronously leave or replace the sheet. */
        fun draw(scrollPx: Int, painter: Painter) {
            val scroll = scrollPx.toLong().coerceIn(0, (end - height).coerceAtLeast(0))
            for (index in boxes.indices) {
                val box = boxes[index]
                val top = box.line.toLong() * row - scroll
                if (top >= height) break
                if (top <= -row) continue
                if (!visible()) return
                painter.draw(box, top.toInt(), box.content(words) ?: continue)
            }
        }

        fun speak(index: Int, announce: (String) -> Unit) {
            if (!visible()) return
            announce(boxes.getOrNull(index)?.content(words) ?: return)
        }
    }

    private var visit = Any()

    fun clear() {
        visit = Any()
    }

    private fun visible(ticket: Any): Boolean {
        if (visit !== ticket || book.pages.isEmpty()) return false
        if (!current()) book.withdraw()
        return visit === ticket && book.pages.isNotEmpty()
    }

    /** Resolve the shown address only while the opening visit is still authorized. */
    fun previousChip(opening: Int, number: Int? = null): Chip? {
        val source = visit
        if (!visible(source)) return null
        val shown = book.previous(number) ?: return null
        if (shown.episode != opening - 1 || !visible(source)) return null
        return Chip(source, shown, opening)
    }

    inner class Chip(private val source: Any, private val shown: Page, private val opening: Int) {
        fun press(
            width: Int,
            height: Int,
            row: Int,
            measureText: (String) -> Int,
            measureEntry: (String) -> Int,
        ): Sheet? {
            if (source !== visit) return null
            return select({ fromChip(shown, opening, shown.episode, shown.signed.id) },
                width, height, row, measureText, measureEntry)
        }
    }

    fun select(
        shown: Page,
        width: Int,
        height: Int,
        row: Int,
        measureText: (String) -> Int,
        measureEntry: (String) -> Int,
    ): Sheet? = select({ shown }, width, height, row, measureText, measureEntry)

    fun select(
        resolve: SignedNotebook.() -> Page?,
        width: Int,
        height: Int,
        row: Int,
        measureText: (String) -> Int,
        measureEntry: (String) -> Int,
    ): Sheet? {
        val prior = visit
        val ticket = Any()
        visit = ticket
        fun visible() = visible(ticket)
        if (!visible()) return null
        val shown = book.resolve()
        if (!visible()) return null
        if (shown == null || book.pages.none { it === shown }) {
            visit = prior
            return null
        }
        // Measurement can synchronously replace this view. Stop forwarding text immediately.
        val boxes = book.layout(
            shown, width, height, row,
            { if (visible()) measureText(it) else 0 },
            { if (visible()) measureEntry(it) else 0 },
        ) ?: return null
        return if (visible()) Sheet(boxes, shown.words, height, row, ::visible) else null
    }
}

private fun PageBox.content(words: List<String>): String? = when (val part = run) {
    is PageRun.Text -> part.value
    is PageRun.Blank -> words.getOrNull(part.position)
    PageRun.LineBreak -> null
}
