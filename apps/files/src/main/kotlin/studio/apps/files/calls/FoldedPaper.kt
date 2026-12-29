package studio.apps.files.calls

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.PersistentList

/** How a paper was left: how he had come to it, what he had touched, and the row at the upper edge. */
internal class PaperMark(
    val found: Int?,
    val touched: PersistentList<Cell>,
    val top: Int,
    val offset: Int,
)

/**
 * The paper as the player has folded it. The row he touched stays under his finger while the others close or open. With
 * the [mark] of his last visit it lies as he left it, unless a search has brought him to another row since.
 */
@Stable
internal class FoldedPaper(
    record: CallRecord,
    val found: Int? = null,
    mark: PaperMark? = null,
) {
    private val last = mark?.takeIf { found == null || it.found == found }
    var record by mutableStateOf(record)
    val list = LazyListState(last?.top ?: found?.dec() ?: TOP, last?.offset ?: TOP)
    var touched by mutableStateOf(record.known(last?.touched.orEmpty()))
        private set
    var held by mutableStateOf<Int?>(null)
        private set
    val left by derivedStateOf { this.record.left(touched) }

    fun mark(): PaperMark = PaperMark(found, touched, list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)

    fun hold(row: Int) {
        held = row
    }

    fun fold(cell: Cell) {
        val row = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == cell.row }
        touched = record.touch(touched, cell)
        if (left.none { it.number == held }) held = null
        val index = left.indexOfFirst { it.number == cell.row }.coerceAtLeast(TOP)
        list.requestScrollToItem(index, -(row?.offset ?: TOP))
    }
}

/** The open paper. What [leave] is given brings it back as it was. */
@Composable
internal fun laid(
    record: CallRecord,
    found: Int?,
    mark: PaperMark?,
    leave: (PaperMark) -> Unit,
): FoldedPaper {
    val paper = remember(found) { FoldedPaper(record, found, mark) }
    SideEffect { paper.record = record }
    DisposableEffect(paper) { onDispose { leave(paper.mark()) } }
    return paper
}

private const val TOP = 0
