package studio.ui.phone.shell

private const val EDGE_LIMIT_DP = 200
private const val EMPTY_HEIGHT = 0

internal enum class Edge { Start, End }

internal data class BubbleSwipe(
    val edge: Edge,
    val top: Int,
    val bottom: Int,
)

/** Coordinates are in window pixels. Only visible, horizontally swipeable rows are submitted. */
internal fun exclusionBands(
    bubbles: List<BubbleSwipe>,
    density: Float,
    height: Int,
): List<BubbleSwipe> {
    if (height <= EMPTY_HEIGHT || !density.isFinite()) return emptyList()
    val budget = (density * EDGE_LIMIT_DP).toInt()
    val left = Edge.entries.associateWith { budget }.toMutableMap()
    return bubbles.mapNotNull { row ->
        val top = row.top.coerceIn(EMPTY_HEIGHT, height)
        val available = left.getValue(row.edge)
        val take = minOf(available, row.bottom.coerceIn(EMPTY_HEIGHT, height) - top)
        if (take <= EMPTY_HEIGHT) return@mapNotNull null
        left[row.edge] = available - take
        row.copy(top = top, bottom = top + take)
    }
}

internal fun homeGesture(
    dx: Float,
    dy: Float,
    slop: Float,
): PhoneAction<Nothing>? = if (dy < -slop && -dy > kotlin.math.abs(dx)) PhoneAction.Home else null
