package studio.media.image

public data class Pixels(
    public val width: Int,
    public val height: Int,
) {
    internal val valid: Boolean get() = width > EMPTY && height > EMPTY

    private companion object {
        const val EMPTY = 0
    }
}

public object Sizing {
    private const val EMPTY = 0
    private const val MIN_PIXEL = 1
    private const val BUCKET_PX = 32
    private const val MAX_SIDE = 4096
    private const val ZOOM = 3L
    private const val AVATAR_DENSITY = 2

    /** Reserve the returned pixel size in layout and request exactly that size from the decoder. */
    public fun thumbnail(bounds: Pixels): Pixels? {
        if (!bounds.valid) return null
        return Pixels(bucket(bounds.width), bucket(bounds.height))
    }

    public fun avatar(sideDp: Int): Pixels? {
        if (sideDp <= EMPTY) return null
        val px = sideDp.coerceAtMost(MAX_SIDE / AVATAR_DENSITY) * AVATAR_DENSITY
        return Pixels(px, px)
    }

    /** Fit within both zoomed window dimensions. The source aspect ratio is preserved to one pixel. */
    public fun viewer(
        window: Pixels,
        source: Pixels,
    ): Pixels? {
        if (!window.valid || !source.valid) return null
        val width = bucket((window.width * ZOOM).coerceAtMost(MAX_SIDE.toLong()).toInt())
        val height = bucket((window.height * ZOOM).coerceAtMost(MAX_SIDE.toLong()).toInt())
        if (source.width <= width && source.height <= height) return source
        return if (source.width.toLong() * height >= source.height.toLong() * width) {
            Pixels(width, (source.height.toLong() * width / source.width).toInt().coerceAtLeast(MIN_PIXEL))
        } else {
            Pixels((source.width.toLong() * height / source.height).toInt().coerceAtLeast(MIN_PIXEL), height)
        }
    }

    private fun bucket(size: Int): Int =
        if (size < BUCKET_PX) size else size.coerceAtMost(MAX_SIDE) / BUCKET_PX * BUCKET_PX
}
