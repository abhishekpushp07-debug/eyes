package studio.apps.files.log

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import studio.apps.files.record.RecordHours
import studio.apps.files.record.RecordLine
import studio.script.model.story.RecordKind

/**
 * A register is one list: its drawing, the headings, the rows. The drawing leaves with the first scroll, so that a low
 * screen belongs to the rows. The headings stay and lie over whatever is above the row that is read.
 */
@Stable
internal class RegisterPage(
    val rows: ImmutableList<LogEntry>,
    kind: RecordKind?,
) {
    /** Null: a plain table. */
    val hours: RecordHours? =
        kind?.let { RecordHours(RecordLine.of(rows), it.form) }?.takeIf { it.line.points.isNotEmpty() }
    private val firstRow = if (hours == null) ONE else ONE + ONE

    /** Where the list opens: with the row that was found, or at its beginning. */
    val start: Int = rows.indexOfFirst { it.matched }.let { if (it < TOP) TOP else firstRow + it - ONE }

    /** A row that can be read already stays where it is. Any other comes to lie right under the headings. */
    suspend fun show(
        number: Int,
        list: LazyListState,
    ) {
        val row = firstRow + number.dec()
        if (list.reads(row)) return
        list.scrollToItem(row)
        list.scrollToItem(row, -list.headings())
    }

    private fun LazyListState.reads(row: Int): Boolean {
        val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == row } ?: return false
        return item.offset >= headings() && item.offset + item.size <= layoutInfo.viewportEndOffset
    }

    /** Where the headings end, wherever they are now. */
    private fun LazyListState.headings(): Int =
        layoutInfo.visibleItemsInfo.firstOrNull { it.key == HEADINGS }?.run { offset + size } ?: TOP

    companion object {
        const val HEADINGS = "headings"
        private const val TOP = 0
        private const val ONE = 1
    }
}
