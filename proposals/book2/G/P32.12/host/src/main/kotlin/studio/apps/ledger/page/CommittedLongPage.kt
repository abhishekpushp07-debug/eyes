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
        val text: String?
            get() = when (val run = box?.run) {
                is PageRun.Text -> run.value
                is PageRun.Blank -> words.getOrNull(run.position)
                PageRun.LineBreak, null -> null
            }
    }

    class Sheet(
        private val boxes: List<PageBox>,
        private val words: List<String>,
        private val visible: () -> Boolean,
    ) {
        val size get() = if (visible()) boxes.size else 0

        operator fun get(index: Int): Cell? {
            if (!visible()) return null
            val box = boxes.getOrNull(index) ?: return null
            return Cell(box, words, visible)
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
        fun visible() = visit === ticket && active() && visit === ticket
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
        return if (visible()) Sheet(boxes, shown.words, ::visible) else null
    }
}
