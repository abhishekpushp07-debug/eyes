package studio.ui.phone.media

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.unit.IntSize
import studio.script.model.ir.AssetRef

private const val OPEN = 1f
private const val CLOSED = 0f
private const val HALF = 0.5f
private const val NONE = 0
private const val LEAST = 1
private const val MAX_SIDE = 4096
private const val DEFAULT_W = 4
private const val DEFAULT_H = 3

/** The decoder caps the output at the original. Preserve aspect until the source header is available. */
public fun AssetRef.displaySize(): IntSize {
    val width = aspect.substringBefore(':').toIntOrNull()?.takeIf { it > NONE } ?: DEFAULT_W
    val height = aspect.substringAfter(':').toIntOrNull()?.takeIf { it > NONE } ?: DEFAULT_H
    val factor = MAX_SIDE.toDouble() / maxOf(width, height)
    return IntSize((width * factor).toInt().coerceAtLeast(LEAST), (height * factor).toInt().coerceAtLeast(LEAST))
}

/** A screen-space rectangle shared by the opening and closing transitions. */
public data class PhotoBounds(
    public val left: Float,
    public val top: Float,
    public val width: Float,
    public val height: Float,
) {
    public fun towards(
        end: PhotoBounds,
        progress: Float,
    ): PhotoBounds {
        val fraction = if (progress.isFinite()) progress.coerceIn(START, END) else START
        if (fraction == START) return this
        if (fraction == END) return end

        fun interpolate(
            from: Float,
            to: Float,
        ) = from + (to - from) * fraction

        return PhotoBounds(
            interpolate(left, end.left),
            interpolate(top, end.top),
            interpolate(width, end.width),
            interpolate(height, end.height),
        )
    }

    private companion object {
        const val START = 0f
        const val END = 1f
    }
}

/** A picture opens out of [origin] and goes back into it. Without one it only appears. */
public fun GraphicsLayerScope.viewerTransform(
    state: ZoomState,
    origin: PhotoBounds?,
    progress: Float,
) {
    val layer = state.layer
    val fitted = state.geometry.fitted
    val center = state.geometry.center
    if (origin == null || fitted.x <= CLOSED || fitted.y <= CLOSED) {
        translationX = layer.offset.x
        translationY = layer.offset.y
        scaleX = layer.scale
        scaleY = layer.scale
        alpha = progress
        return
    }
    val startX = origin.left + origin.width * HALF - center.x
    val startY = origin.top + origin.height * HALF - center.y
    val initialX = origin.width / fitted.x
    val initialY = origin.height / fitted.y
    translationX = startX * (OPEN - progress) + layer.offset.x * progress
    translationY = startY * (OPEN - progress) + layer.offset.y * progress
    scaleX = initialX * (OPEN - progress) + layer.scale * progress
    scaleY = initialY * (OPEN - progress) + layer.scale * progress
    alpha = OPEN
}
