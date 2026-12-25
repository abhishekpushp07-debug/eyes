package studio.apps.chat.timeline

import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import studio.kernel.Log

/** Consume a route once, including a miss. Later reveals must never activate a previously hidden sequence. */
@Composable
internal fun <R> jumpTarget(
    seq: Long?,
    rows: Timeline<R>,
    list: LazyListState,
    motion: JumpMotion,
    reduced: Boolean,
) {
    if (seq == null) return
    val current = rememberUpdatedState(rows)
    LaunchedEffect(seq, list, motion) {
        if (rows.indexOf(seq) == null) {
            ignoredJump()
        } else {
            val layout = list.placedLayout()
            val plan = current.value.jumpTo(seq, layout::geometry, ::ignoredJump)
            if (plan != null) motion.execute(plan, list, reduced)
        }
    }
}

/** A flow collector can resume during placement. Wait for a frame before a jump can trigger remeasurement. */
internal suspend fun LazyListState.placedLayout(): LazyListLayoutInfo =
    snapshotFlow { layoutInfo }
        .filter { it.visibleItemsInfo.isNotEmpty() }
        .map { withFrameNanos { layoutInfo } }
        .first { it.visibleItemsInfo.isNotEmpty() }

private fun ignoredJump() {
    Log.d("Chat") { "Unavailable message target" }
}

/** Use measured offsets where available. Estimate an offscreen row from this viewport and refine after placement. */
private fun LazyListLayoutInfo.geometry(index: Int): JumpGeometry {
    val visible = visibleItemsInfo
    val placed = visible.firstOrNull { it.index == index }
    val height = placed?.size ?: visible.sumOf { it.size } / visible.size
    val first = visible.first()
    val distance = placed?.offset?.toLong() ?: first.offset + (index - first.index).toLong() * height
    return JumpGeometry(distance, height, viewportSize.height)
}
