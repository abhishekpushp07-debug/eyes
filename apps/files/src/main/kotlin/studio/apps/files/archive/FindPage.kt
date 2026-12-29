package studio.apps.files.archive

import androidx.compose.foundation.lazy.LazyListState
import kotlin.math.roundToInt

/**
 * Brings each find to the reader. The next letter asks from the line the reader chose, when the search opened or by a
 * scroll of their own. A page that this class turned itself is no such choice, or typing would walk through the book.
 */
internal class FindPage(
    private val book: ArchiveBook,
    private val list: LazyListState,
    /** How far below the top of its message a glyph stands, for a page of this width. */
    private val depth: (text: String, glyph: Int, width: Int) -> Float,
) {
    private var top = list.firstVisibleItemIndex
    private var chosen = book.line(top)

    fun from(): Int {
        val now = list.firstVisibleItemIndex
        if (now != top) {
            top = now
            chosen = book.line(now)
        }
        return chosen
    }

    /** The line with the find stands in the middle, not its message: a message can be taller than the page. */
    suspend fun show(mark: BookMark) {
        val row = book.row(mark.line) ?: return
        from()
        val page = list.layoutInfo
        val middle = (page.viewportStartOffset + page.viewportEndOffset) / HALF
        val find = depth(book.lines[mark.line.dec()], mark.glyphs.first, page.viewportSize.width)
        try {
            list.scrollToItem(row, (find - middle).roundToInt())
        } finally {
            top = list.firstVisibleItemIndex
        }
    }

    private companion object {
        const val HALF = 2f
    }
}
