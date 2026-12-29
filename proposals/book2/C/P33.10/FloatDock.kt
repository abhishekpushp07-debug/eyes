package studio.ui.phone.shell

/** Private pixel model. Bounds exclude shell insets. Drops are window origins.
 * Equal distances use declaration order. A null placement suspends the layer.
 */
internal class FloatDock(val bounds: IntSize, private val window: IntSize) {
    data class IntSize(val width: Int, val height: Int) {
        init { require(width >= 0 && height >= 0) }
    }
    data class Offset(val x: Int, val y: Int)
    data class IntRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        init { require(left <= right && top <= bottom) }
        fun intersects(other: IntRect) =
            maxOf(left, other.left) < minOf(right, other.right) &&
            maxOf(top, other.top) < minOf(bottom, other.bottom)
    }
    enum class Corner { TopLeft, TopRight, BottomLeft, BottomRight }
    data class Placement(val corner: Corner, val origin: Offset)

    private val dx = bounds.width - window.width
    private val dy = bounds.height - window.height
    private var last = Offset(dx, 0)

    init { require(window.width > 0 && window.height > 0) }

    fun settle(at: Offset, occupied: List<IntRect>): Placement? {
        if (dx < 0 || dy < 0) return null
        // A drag stops at the usable edge. Off-edge swipes are a distinct input.
        val x = at.x.coerceIn(0, dx)
        val y = at.y.coerceIn(0, dy)
        val nearest = Corner.entries.map { corner ->
            val left = if (corner == Corner.TopLeft || corner == Corner.BottomLeft) 0 else dx
            val top = if (corner == Corner.TopLeft || corner == Corner.TopRight) 0 else dy
            Placement(corner, Offset(left, top))
        }.filter { (_, p) ->
            val box = IntRect(p.x, p.y, p.x + window.width, p.y + window.height)
            occupied.none(box::intersects)
        }.minByOrNull { (_, p) ->
            val horizontal = p.x.toLong() - x
            val vertical = p.y.toLong() - y
            horizontal * horizontal + vertical * vertical
        }
        if (nearest != null) last = nearest.origin
        return nearest
    }

    fun avoid(occupied: List<IntRect>) = settle(last, occupied)
}
