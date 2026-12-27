package studio.apps.chat.timeline

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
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

    fun reveal(slice: EarlierSlice): Boolean {
        val owner = current ?: return false
        if (!active()) return false
        owner.reveal(HistoryRequest(slice, active))
        return true
    }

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
                owner.reveal(HistoryRequest(slice, active))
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
    fun show(footer: Int = ZERO) = list.requestScrollToItem(index, offset + distance + footer)
}

internal class HistoryRequest(
    val slice: EarlierSlice,
    val active: () -> Boolean,
)

// An explicit reveal across the follow threshold creates a new footer. Measure it before the list.
internal class HistoryReveal {
    private var requested by mutableStateOf<HistoryRequest?>(null)
    val measuring get() = requested?.active?.invoke() == true

    fun cancelIf(interrupted: Boolean) {
        if (interrupted || requested?.active?.invoke() == false) requested = null
    }

    fun request(
        request: HistoryRequest,
        near: Boolean,
        offset: Float,
        density: Float,
    ) {
        val slice = request.slice
        val crosses = near && (offset + slice.distance) / density > FOLLOW_LATEST_DP
        requested = request.takeIf { crosses }
        if (!crosses) slice.show()
    }

    fun measure(modifier: Modifier): Modifier {
        val request = requested ?: return modifier
        return modifier.onSizeChanged { size ->
            if (requested !== request) return@onSizeChanged
            requested = null
            if (!request.active()) return@onSizeChanged
            val pending = request.slice
            val list = pending.list
            if (!list.isScrollInProgress && list.firstVisibleItemIndex == pending.index &&
                list.firstVisibleItemScrollOffset == pending.offset &&
                list.layoutInfo.visibleItemsInfo.any { it.key == pending.seq.toLong() }
            ) {
                pending.show(size.height)
            }
        }
    }
}

private const val HALF = 2
private const val ZERO = 0

// A media row can still show its caption while a child control is cut off.
internal fun Item.Bubble.needsReveal(
    visibleHeight: Float,
    minimum: Float,
    fullHeight: Int,
    available: Int,
): Boolean =
    visibleHeight < available && (visibleHeight < minimum || (body is Body.Media && visibleHeight < fullHeight))

internal fun LazyListState.earlierSlice(
    rows: Timeline<Item?>,
    thread: ThreadId,
    anchors: EvidenceAnchors,
    minHeight: Float,
    viewport: LayoutCoordinates,
): EarlierSlice? {
    val area = viewport.edgeArea(layoutInfo.viewportSize, ZERO) ?: return null
    val entry = layoutInfo.edgeSlot(area, top = true) ?: return null
    val item = entry.liveMessage(rows) ?: return null
    val source = anchors.source(thread, item.seq) ?: return null
    val visible = source.visibleInRoot()
    val missing = visible.top - source.positionInRoot().y
    if (visible.isEmpty || missing <= ZERO) return null
    if (!item.needsReveal(visible.height, minHeight, source.size.height, area.height)) return null
    val space = area.height - visible.height.toInt()
    val step = minOf(ceil(missing).toInt(), space, layoutInfo.viewportSize.height / HALF)
    return EarlierSlice(this, item.seq, firstVisibleItemIndex, firstVisibleItemScrollOffset, step)
}

private fun LazyListItemInfo.liveMessage(rows: Timeline<Item?>): Item.Bubble? {
    if (index >= rows.size) return null
    val item = rows[index] as? Item.Bubble ?: return null
    if (item.body !is Body.Text && item.body !is Body.Media && item.body !is Body.Forward) return null
    return item.takeIf { !it.meta.forwarded && key == it.seq.toLong() }
}
