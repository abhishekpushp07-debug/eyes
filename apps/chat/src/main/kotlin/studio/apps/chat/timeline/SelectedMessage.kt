package studio.apps.chat.timeline

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import studio.engine.query.Timeline

/** Resolve once against the revealed prefix. Later message deliveries must not pull the reader back. */
@Composable
internal fun revealSelectedMessage(
    at: Long?,
    frame: Timeline,
    state: LazyListState,
) {
    if (at == null) return
    val index = frame.items.binarySearchBy(at) { it.seq.toLong() }
    if (index < 0) return
    LaunchedEffect(state, at) {
        val info = snapshotFlow { state.layoutInfo }.first { it.totalItemsCount >= frame.items.size }
        val slot = info.totalItemsCount - index - 1
        val height = info.viewportEndOffset - info.viewportStartOffset
        state.scrollToItem(slot, -height / HALF)
    }
}

private const val HALF = 2
