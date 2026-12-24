package studio.apps.chat.timeline

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import studio.engine.query.Timeline

/** Resolve once against the revealed prefix. Later message deliveries must not pull the reader back. */
@Composable
internal fun revealSelectedMessage(
    at: Long?,
    frame: Timeline,
    state: LazyListState,
    displayedRows: Int,
) {
    if (at == null) return
    val index = frame.items.binarySearchBy(at) { it.seq.toLong() }
    if (index < FIRST_ROW) return
    // A typing row may appear or disappear in the same frame as a selection.
    val expected = rememberUpdatedState(displayedRows)
    LaunchedEffect(state, at) {
        val info =
            snapshotFlow { state.layoutInfo.takeIf { it.totalItemsCount == expected.value } }
                .filterNotNull()
                .first()
        val slot = info.totalItemsCount - index.inc()
        val height = info.viewportEndOffset - info.viewportStartOffset
        state.scrollToItem(slot, -height / HALF)
    }
}

private const val FIRST_ROW = 0
private const val HALF = 2
