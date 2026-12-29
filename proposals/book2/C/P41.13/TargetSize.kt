package studio.ui.kit.touch

import kotlin.math.ceil

/** Reserve these dimensions in layout. The audit observes the resulting clickable bounds. */
public class TargetSize(density: Float, largerControls: Boolean) {
    init { require(density.isFinite() && density > 0f) }

    private fun px(dp: Int, density: Float): Int {
        val pixels = ceil(dp * density.toDouble())
        require(pixels in 1.0..Int.MAX_VALUE.toDouble())
        return pixels.toInt()
    }

    public val minimumPx: Int = px(if (largerControls) 56 else 48, density)
    public val gapPx: Int = px(if (largerControls) 8 else 4, density)
    private val limit = if (largerControls) 2 else 3
    private val normalRow = 3L * px(48, density) + 2L * px(4, density)

    public data class Area(val widthPx: Int, val heightPx: Int)
    public data class Grid(val columns: Int, val tilePx: Int)

    public fun pressable(widthPx: Int, heightPx: Int): Area {
        require(widthPx >= 0 && heightPx >= 0)
        return Area(maxOf(widthPx, minimumPx), maxOf(heightPx, minimumPx))
    }

    /** Null asks the host for a wider layout. Never shrink or overlap targets to fit. */
    public fun picker(widthPx: Int): Grid? {
        if (widthPx < minimumPx) return null
        // If two ordinary tiles already fill the row, a wider gap would make them smaller.
        if (limit == 2 && widthPx < normalRow) return Grid(1, widthPx)
        for (count in limit downTo 2) {
            val tile = (widthPx - (count - 1L) * gapPx) / count
            if (tile >= minimumPx) return Grid(count, tile.toInt())
        }
        return Grid(1, widthPx)
    }

    public enum class Aid { ZoomIn, ZoomOut, Loupe }

    /** Supply one current screen-space hit test per immutable region, including the viewer's slop. */
    public fun <T : Any> photo(regions: List<T>, offer: (Aid) -> Unit): ((T) -> Boolean) -> T? {
        val displayed = regions.toList()
        Aid.entries.forEach(offer)
        return { hit -> displayed.singleOrNull(hit) }
    }
}
