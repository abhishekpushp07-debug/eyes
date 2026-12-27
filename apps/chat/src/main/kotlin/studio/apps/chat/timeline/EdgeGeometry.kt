package studio.apps.chat.timeline

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import kotlin.math.ceil
import kotlin.math.floor

// boundsInRoot accounts for clipping layers, but the Compose host need not have one.
internal fun LayoutCoordinates.visibleInRoot(): Rect =
    boundsInRoot().intersect(Rect(Offset.Zero, findRootCoordinates().size.toSize()))

// Buttons are placed in whole local pixels. Round both edges inward before testing clearance.
internal fun LayoutCoordinates.edgeArea(
    viewport: IntSize,
    target: Int,
): IntRect? {
    if (!isAttached || viewport.width > size.width || viewport.height > size.height) return null
    val visible = visibleInRoot()
    if (visible.isEmpty) return null
    val root = findRootCoordinates()
    val start = localPositionOf(root, visible.topLeft)
    val end = localPositionOf(root, visible.bottomRight)
    return IntRect(
        ceil(start.x).toInt(),
        ceil(start.y).toInt(),
        minOf(viewport.width, floor(end.x).toInt()),
        minOf(viewport.height, floor(end.y).toInt()),
    ).takeIf { it.width >= target && it.height >= target }
}

// The reverse list reports offsets from the bottom, including slots outside the host.
internal fun LazyListLayoutInfo.edgeSlot(
    area: IntRect,
    top: Boolean,
): LazyListItemInfo? {
    val slots = visibleItemsInfo
    for (index in if (top) slots.indices.reversed() else slots.indices) {
        val slot = slots[index]
        val bottom = viewportSize.height - slot.offset
        if (maxOf(bottom - slot.size, area.top) < minOf(bottom, area.bottom)) return slot
    }
    return null
}

internal fun LayoutCoordinates.revealDistance(
    crop: Rect,
    height: Int,
    top: Boolean,
): Int {
    val y = positionInRoot().y
    val missing = if (top) crop.top - y else y + size.height - crop.bottom
    val delta = minOf(ceil(missing).toInt(), height - crop.height.toInt())
    return if (top) delta else -delta
}
