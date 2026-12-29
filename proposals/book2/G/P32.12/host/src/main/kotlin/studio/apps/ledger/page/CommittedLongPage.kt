package studio.apps.ledger.page

import studio.apps.ledger.book.NotebookMemory.Page
import studio.apps.ledger.book.SignedNotebook

/** One focused publication. A second selection, even of the same page, retires the first layout. */
internal class CommittedLongPage(
    private val book: SignedNotebook,
    private val current: () -> Boolean,
) {
    class Cell(val box: PageBox, val text: String)

    class Sheet(
        private val boxes: List<PageBox>,
        private val words: List<String>,
        private val visible: () -> Boolean,
    ) {
        val size get() = if (visible()) boxes.size else 0

        operator fun get(index: Int): Cell? {
            if (!visible()) return null
            val box = boxes.getOrNull(index) ?: return null
            val text = when (val run = box.run) {
                is PageRun.Text -> run.value
                is PageRun.Blank -> words.getOrNull(run.position) ?: return null
                PageRun.LineBreak -> return null
            }
            return Cell(box, text)
        }
    }

    private var visit: Any? = null

    fun clear() {
        visit = null
    }

    private fun active(): Boolean {
        if (!current()) book.withdraw()
        return book.pages.isNotEmpty()
    }

    fun select(
        shown: Page,
        width: Int,
        height: Int,
        row: Int,
        measureText: (String) -> Int,
        measureEntry: (String) -> Int,
    ): Sheet? {
        if (book.pages.none { it === shown }) return null
        val ticket = Any()
        visit = ticket
        fun visible() = visit === ticket && active() && visit === ticket
        if (!visible()) return null
        // Measurement can synchronously replace this view. Stop forwarding text immediately.
        val boxes = book.layout(
            shown, width, height, row,
            { if (visible()) measureText(it) else 0 },
            { if (visible()) measureEntry(it) else 0 },
        ) ?: return null
        return if (visible()) Sheet(boxes, shown.words, ::visible) else null
    }
}
