package studio.apps.chat.media

import kotlin.math.roundToInt

internal enum class AlbumKind { PHOTO, SCREENSHOT, SCAN }

internal data class AlbumTile(
    val index: Int,
    val bounds: PhotoBounds,
    val hiddenCount: Int,
)

internal object Album {
    private const val START = 0
    private const val SECOND = 1
    private const val PAIR = 2
    private const val TRIO = 3
    private const val GRID = 4
    private const val FULL = 1f
    private const val HALF = 0.5f
    private const val EDGE = 0f
    private const val FLING_SECONDS = 0.18f

    /** Bounds are fractions of the reserved bubble. The badge counts only images behind the last tile. */
    fun tiles(count: Int): List<AlbumTile> {
        val visible = count.coerceIn(START, GRID)
        return List(visible) { index ->
            val bounds =
                when {
                    visible == SECOND -> PhotoBounds(EDGE, EDGE, FULL, FULL)
                    visible == PAIR -> PhotoBounds(index * HALF, EDGE, HALF, FULL)
                    visible == TRIO && index == START -> PhotoBounds(EDGE, EDGE, HALF, FULL)
                    visible == TRIO -> PhotoBounds(HALF, (index - SECOND) * HALF, HALF, HALF)
                    else -> PhotoBounds(index % PAIR * HALF, index / PAIR * HALF, HALF, HALF)
                }
            AlbumTile(index, bounds, if (index == visible - SECOND) count - visible else START)
        }
    }

    /** Page-space input, positive in reading order. A fling advances by at most one page. */
    fun snap(
        page: Int,
        count: Int,
        fraction: Float,
        pagesPerSecond: Float,
    ): Int? {
        if (count <= START) return null
        val current = page.coerceIn(START, count - SECOND)
        if (!fraction.isFinite() || !pagesPerSecond.isFinite()) return current
        val delta = (fraction + pagesPerSecond * FLING_SECONDS).coerceIn(-FULL, FULL).roundToInt()
        return (current + delta).coerceIn(START, count - SECOND)
    }
}
