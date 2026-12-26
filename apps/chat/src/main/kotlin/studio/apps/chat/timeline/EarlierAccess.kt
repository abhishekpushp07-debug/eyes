package studio.apps.chat.timeline

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.ui.phone.plugin.EvidenceAnchors
import kotlin.math.ceil

internal val LocalEarlierAccess = staticCompositionLocalOf<EarlierAccess?> { null }

// The header reads the clipped edge only when its menu is open. The row still owns its gestures.
internal class EarlierAccess(
    private val thread: ThreadId,
    private val anchors: EvidenceAnchors,
    private val active: () -> Boolean,
) {
    var current: FollowLatest? = null

    fun offer(thread: ThreadId): (() -> Boolean)? {
        if (thread != this.thread || !active()) return null
        val owner = current ?: return null
        val slice = owner.earlierSlice(thread, anchors) ?: return null
        var used = false
        return {
            if (used || !active() || current !== owner || owner.earlierSlice(thread, anchors) != slice) {
                false
            } else {
                used = true
                slice.show()
                true
            }
        }
    }
}

@Composable
internal fun bindEarlierAccess(follow: FollowLatest) {
    val access = LocalEarlierAccess.current ?: return
    DisposableEffect(access, follow) {
        access.current = follow
        onDispose { if (access.current === follow) access.current = null }
    }
}

internal data class EarlierSlice(
    val list: LazyListState,
    val seq: Int,
    val index: Int,
    val offset: Int,
    val distance: Int,
) {
    // Reverse layout. Move only the missing part, never beyond half the screen for a tall message.
    fun show() = list.requestScrollToItem(index, offset + distance)
}

private const val HALF = 2
private const val ZERO = 0

internal fun LazyListState.earlierSlice(
    rows: Timeline<Item?>,
    thread: ThreadId,
    anchors: EvidenceAnchors,
    minHeight: Float,
): EarlierSlice? {
    val item = firstLiveMessage(rows) ?: return null
    val source = anchors.source(thread, item.seq) ?: return null
    val visible = source.boundsInRoot()
    val missing = visible.top - source.positionInRoot().y
    if (visible.isEmpty || visible.height >= minHeight || missing <= ZERO) return null
    val step = ceil(missing).toInt().coerceAtMost(layoutInfo.viewportSize.height / HALF)
    return EarlierSlice(this, item.seq, firstVisibleItemIndex, firstVisibleItemScrollOffset, step)
}

private fun LazyListState.firstLiveMessage(rows: Timeline<Item?>): Item.Bubble? {
    val entry = layoutInfo.visibleItemsInfo.maxByOrNull { it.index } ?: return null
    if (entry.index >= rows.size) return null
    val item = rows[entry.index] as? Item.Bubble ?: return null
    if (item.body !is Body.Text && item.body !is Body.Media) return null
    return item.takeIf { !it.meta.forwarded && entry.key == it.seq.toLong() }
}
