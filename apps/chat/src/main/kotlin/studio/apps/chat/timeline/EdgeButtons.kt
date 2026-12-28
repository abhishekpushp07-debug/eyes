package studio.apps.chat.timeline

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import studio.apps.chat.gesture.expandedTouchBounds
import studio.engine.world.Item
import studio.script.model.ir.Body

private const val ZERO = 0
private const val BOTH = 2
private const val DOWN = 90f

internal data class EdgeButton(
    val item: Item.Bubble,
    val offset: IntOffset,
    val top: Boolean,
    val bounds: Rect,
    val reveal: EarlierSlice,
) {
    fun chevronRotation(direction: LayoutDirection): Float {
        val rtl = direction == LayoutDirection.Rtl
        return if (top == rtl) DOWN else -DOWN
    }
}

internal class EdgeButtons(
    private val list: LazyListState,
    private val rows: Timeline<Item?>,
    private val target: Int,
    val access: EarlierAccess,
    private val sourceFor: (Int) -> LayoutCoordinates?,
) {
    private fun bubble(row: LazyListItemInfo): Item.Bubble? {
        val item = if (row.index < rows.size) rows[row.index] as? Item.Bubble else null
        return item?.takeIf { it.seq >= ZERO && it.seq.toLong() == row.key && !it.meta.forwarded }
    }

    private fun compact(
        item: Item.Bubble,
        crop: Rect,
        top: Float,
    ): EarlierSlice? {
        if (item.body !is Body.Text) return null
        val recovery = access.photos.textRows[item.seq]?.recovery(crop) ?: return null
        val inset = crop.top - top
        if (inset < ZERO || inset * BOTH >= recovery.gap) return null
        return EarlierSlice(list, item.seq, -inset.toInt(), recovery)
    }

    private fun reveal(
        item: Item.Bubble,
        source: LayoutCoordinates,
        frame: LayoutCoordinates,
        top: Boolean,
        available: Int,
    ): EarlierSlice? {
        val crop = source.visibleInRoot()
        if (crop.isEmpty) return null
        val y = source.positionInRoot().y
        val cut = if (top) crop.top > y else crop.bottom < y + source.size.height
        if (!cut) {
            // A whole compact line can lose More while the top of its touch target is still clipped.
            return if (top) compact(item, crop, frame.visibleInRoot().top) else null
        }
        val child = access.clippedTranscript(source, crop, top, available)
        if (child == null && !item.needsReveal(crop.height, target.toFloat(), source.size.height, available)) {
            return null
        }
        val step = child?.distance ?: source.revealDistance(crop, available, top)
        return EarlierSlice(list, item.seq, step, child)
    }

    fun current(
        button: EdgeButton,
        frame: LayoutCoordinates,
    ): Boolean = !list.isScrollInProgress && find(list.layoutInfo, frame, button.top) == button

    private fun find(
        info: LazyListLayoutInfo,
        frame: LayoutCoordinates,
        top: Boolean,
    ): EdgeButton? {
        val area = frame.edgeArea(info.viewportSize, target) ?: return null
        val slot = info.edgeSlot(area, top) ?: return null
        val item = bubble(slot) ?: return null
        val source = sourceFor(item.seq) ?: return null
        val reveal = reveal(item, source, frame, top, area.height) ?: return null
        val crop = source.visibleInRoot()
        val offset = area.cornerOffset(crop.center.x < frame.visibleInRoot().center.x, top)
        val corner = frame.localToRoot(Offset(offset.x.toFloat(), offset.y.toFloat()))
        val button = Rect(corner, Size(target.toFloat(), target.toFloat()))
        if (!clear(info, button, offset.y)) return null
        return EdgeButton(item, offset, top, button, reveal)
    }

    private fun IntRect.cornerOffset(
        oppositeLeft: Boolean,
        topEdge: Boolean,
    ) = IntOffset(if (oppositeLeft) right - target else left, if (topEdge) top else bottom - target)

    fun buttons(
        info: LazyListLayoutInfo,
        frame: LayoutCoordinates,
    ): List<EdgeButton> {
        val upper = find(info, frame, true)
        val lower = find(info, frame, false)
        return listOfNotNull(upper, lower?.takeIf { upper == null || !upper.bounds.overlaps(it.bounds) })
    }

    // Include every adjacent row, even a short text row whose touch bounds exceed the paint.
    private fun clear(
        info: LazyListLayoutInfo,
        button: Rect,
        localTop: Int,
    ): Boolean {
        for (slot in info.visibleItemsInfo) {
            val bottom = info.viewportSize.height - slot.offset
            if (bottom + target / BOTH <= localTop || bottom - slot.size - target / BOTH >= localTop + target) continue
            val item = bubble(slot) ?: return false
            val bounds = sourceFor(item.seq)?.expandedTouchBounds(button.size) ?: return false
            if (bounds.isEmpty || bounds.overlaps(button)) return false
        }
        return true
    }
}
