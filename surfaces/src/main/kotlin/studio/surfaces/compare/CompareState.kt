package studio.surfaces.compare

internal data class ImagePoint(
    val x: Float,
    val y: Float,
)

private const val LEFT = 0f
private const val RIGHT = 1f
private const val CENTER = 0.5f

/** Frame coordinates are fractions of the fitted image, after letterbox removal. */
internal data class SharedTransform(
    val scale: Float,
    val pan: ImagePoint,
) {
    init {
        require(scale.isFinite() && scale > LEFT && pan.x.isFinite() && pan.y.isFinite())
    }

    fun screen(p: ImagePoint): ImagePoint =
        ImagePoint((p.x - CENTER) * scale + CENTER + pan.x, (p.y - CENTER) * scale + CENTER + pan.y)

    fun image(p: ImagePoint): ImagePoint? {
        val source =
            ImagePoint((p.x - CENTER - pan.x) / scale + CENTER, (p.y - CENTER - pan.y) / scale + CENTER)
        return source.takeIf { it.x in LEFT..RIGHT && it.y in LEFT..RIGHT }
    }
}

internal class CompareState {
    var divider = CENTER
        private set
    var holdingEarlier = false

    val earlierClip: Float get() = if (holdingEarlier) RIGHT else divider

    fun move(fraction: Float) {
        if (fraction.isFinite()) divider = fraction.coerceIn(LEFT, RIGHT)
    }
}
