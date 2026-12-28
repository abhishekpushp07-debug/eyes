package studio.apps.chat.timeline

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import studio.apps.chat.PressBounds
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
    val photos = PhotoRoutes(thread, active)
    var current: FollowLatest? = null
    var beforeReveal by mutableStateOf<Pair<LazyListState, LazyListLayoutInfo>?>(null)

    val transcripts = mutableStateListOf<PressBounds>()

    fun owns(thread: ThreadId): Boolean = thread == this.thread && current != null && active()

    fun source(seq: Int) = anchors.source(thread, seq)

    // A long caption can fill the history even with only a sliver of its toggle visible.
    fun clippedTranscript(
        source: LayoutCoordinates,
        crop: Rect,
        top: Boolean,
        available: Int,
    ): TranscriptCut? {
        if (source.size.height <= available) return null
        return transcripts.firstNotNullOfOrNull { it.cut(crop, top, available) }
    }

    // A replacement can have the same sequence, scroll offset and clipped height.
    private fun request(
        owner: FollowLatest,
        slice: EarlierSlice,
    ): HistoryRequest? {
        val source = anchors.source(thread, slice.seq) ?: return null
        return HistoryRequest(slice, this) {
            active() && current === owner && anchors.source(thread, slice.seq) === source && slice.current()
        }
    }

    fun reveal(slice: EarlierSlice): Boolean {
        val owner = current ?: return false
        val request = request(owner, slice) ?: return false
        if (!request.active()) return false
        owner.reveal(request)
        return true
    }

    fun offer(thread: ThreadId): (() -> Boolean)? {
        if (thread != this.thread || !active()) return null
        val owner = current ?: return null
        val slice = owner.earlierSlice(this) ?: return null
        val request = request(owner, slice) ?: return null
        var used = false
        return {
            if (used || !request.active() || owner.earlierSlice(this) != slice) {
                false
            } else {
                used = true
                owner.reveal(request)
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
        onDispose {
            if (access.current === follow) {
                access.current = null
                access.beforeReveal = null
            }
        }
    }
}

internal sealed interface RevealCut

internal data class TranscriptCut(
    val press: PressBounds,
    val token: Any,
    val distance: Int,
) : RevealCut

private fun PressBounds.cut(
    crop: Rect,
    top: Boolean,
    available: Int,
): TranscriptCut? {
    val issued = token ?: return null
    val child = exposed ?: return null
    val visible = child.visibleInRoot()
    if (child.size.height > available || visible.isEmpty || !crop.overlaps(visible)) return null
    val y = child.positionInRoot().y
    val missing = if (top) crop.top - y else y + child.size.height - crop.bottom
    if (missing <= ZERO) return null
    val step = ceil(missing).toInt()
    return TranscriptCut(this, issued, if (top) step else -step)
}

internal data class EarlierSlice(
    val list: LazyListState,
    val seq: Int,
    val distance: Int,
    val child: RevealCut? = null,
    private val position: Pair<Int, Int> = list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset,
) {
    val index get() = position.first
    val offset get() = position.second

    fun current(): Boolean = child !is TranscriptCut || child.press.token === child.token

    // Reverse layout. Move only the missing part of the message or its clipped control.
    fun show(footer: Int = ZERO) = list.requestScrollToItem(index, offset + distance + footer)
}

internal class HistoryRequest(
    slice: EarlierSlice,
    private val access: EarlierAccess,
    current: () -> Boolean,
) {
    private val text = access.photos.textRows[slice.seq]
    private val recovery = slice.child as? TextRecovery ?: text?.recovery()
    val active = { current() && (recovery == null || recovery == access.photos.textRows[slice.seq]?.recovery()) }

    // The reverse list pins the bottom of a row. Include its new padding only at the upper edge.
    private val upper = slice.distance > ZERO || slice.child is TextRecovery
    val slice = if (recovery != null && upper) slice.copy(distance = slice.distance + recovery.gap) else slice

    fun show(footer: Int = ZERO) {
        if (recovery != null && recovery.gap > NO_TEXT_GAP) text?.reserve(recovery.gap)
        access.beforeReveal = slice.list to slice.list.layoutInfo
        slice.show(footer)
    }
}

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
        if (!crosses) request.show()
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
                request.show(size.height)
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
    minHeight: Float,
    viewport: LayoutCoordinates,
    access: EarlierAccess,
): EarlierSlice? {
    val area = viewport.edgeArea(layoutInfo.viewportSize, ZERO) ?: return null
    val entry = layoutInfo.edgeSlot(area, top = true) ?: return null
    val item = entry.liveMessage(rows) ?: return null
    val source = access.source(item.seq) ?: return null
    val visible = source.visibleInRoot()
    val missing = visible.top - source.positionInRoot().y
    if (visible.isEmpty || missing <= ZERO) return null
    val child = access.clippedTranscript(source, visible, top = true, available = area.height)
    if (child != null) return EarlierSlice(this, item.seq, child.distance, child)
    if (!item.needsReveal(visible.height, minHeight, source.size.height, area.height)) return null
    val space = area.height - visible.height.toInt()
    val step = minOf(ceil(missing).toInt(), space, layoutInfo.viewportSize.height / HALF)
    return EarlierSlice(this, item.seq, step)
}

private fun LazyListItemInfo.liveMessage(rows: Timeline<Item?>): Item.Bubble? {
    if (index >= rows.size) return null
    val item = rows[index] as? Item.Bubble ?: return null
    if (item.body !is Body.Text && item.body !is Body.Media && item.body !is Body.Forward) return null
    return item.takeIf { !it.meta.forwarded && key == it.seq.toLong() }
}
