package studio.apps.chat.media

public object TitleArtSlots {
    public enum class Shape { SQUARE, TALL, WIDE }

    public enum class Preset(public val shape: Shape, public val maxSidePx: Int, public val maxBytes: Long) {
        AVATAR(Shape.SQUARE, 512, 60_000),
        WALLPAPER(Shape.TALL, 1440, 300_000),
        COVER(Shape.WIDE, 1600, 250_000),
        BANNER(Shape.WIDE, 1600, 250_000);

        /** Preflight the final oriented still using measured dimensions and encoded file length. */
        public fun error(width: Int, height: Int, bytes: Long): String? {
            val reason = when {
                width <= 0 || height <= 0 || bytes <= 0 -> "expected positive dimensions and bytes"
                maxOf(width, height) > maxSidePx -> "maximum side $maxSidePx px"
                bytes > maxBytes -> "maximum ${maxBytes / 1000} KB ($maxBytes bytes)"
                shape == Shape.SQUARE && width != height -> "expected square"
                shape == Shape.TALL && width >= height -> "expected tall"
                shape == Shape.WIDE && width <= height -> "expected wide"
                else -> return null
            }
            return "${name.lowercase()} $reason"
        }
    }

    public sealed interface Avatar {
        public data class Picture(val assetId: String) : Avatar
        public data class Initials(val text: String) : Avatar
    }

    /** The host supplies its existing initials renderer's text only when needed. */
    public fun avatar(assetId: String?, initials: () -> String): Avatar =
        if (assetId.isNullOrBlank()) Avatar.Initials(initials()) else Avatar.Picture(assetId)

    /** Coordinates are fractions of the visible square after cropping. */
    public fun insideAvatar(x: Double, y: Double): Boolean {
        if (x !in 0.0..1.0 || y !in 0.0..1.0) return false
        val dx = x - 0.5
        val dy = y - 0.5
        return dx * dx + dy * dy <= 0.25
    }

    /** Half-open bounds in the visible slot, normalized after cropping. */
    public data class Rect(val left: Double, val top: Double, val right: Double, val bottom: Double) {
        init {
            require(left >= 0 && left < right && right <= 1 && top >= 0 && top < bottom && bottom <= 1)
        }

        internal fun without(mask: Rect): List<Rect> {
            if (mask.left >= right || mask.right <= left || mask.top >= bottom || mask.bottom <= top) {
                return listOf(this)
            }
            // Any clear rectangle lies entirely on at least one of these four sides.
            return buildList {
                if (top < mask.top) add(copy(bottom = mask.top))
                if (left < mask.left) add(copy(right = mask.left))
                if (mask.right < right) add(copy(left = mask.right))
                if (mask.bottom < bottom) add(copy(top = mask.bottom))
            }
        }
    }

    private val frame = Rect(0.0, 0.0, 1.0, 1.0)

    private fun largest(candidates: List<Rect>): Rect? =
        candidates.maxByOrNull { (it.right - it.left) * (it.bottom - it.top) }

    public fun wallpaper(clock: Rect, icons: Rect): Rect? =
        largest(frame.without(clock).flatMap { it.without(icons) })

    public fun hub(title: Rect): Rect? = largest(frame.without(title))
}
