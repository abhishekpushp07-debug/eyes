package studio.ui.phone.media

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.min

public data class ImagePoint(
    public val x: Float,
    public val y: Float,
) {
    public operator fun plus(other: ImagePoint): ImagePoint = ImagePoint(x + other.x, y + other.y)

    public operator fun minus(other: ImagePoint): ImagePoint = ImagePoint(x - other.x, y - other.y)

    public operator fun times(factor: Float): ImagePoint = ImagePoint(x * factor, y * factor)

    public val finite: Boolean get() = x.isFinite() && y.isFinite()

    public companion object {
        private const val ZERO = 0f
        public val Origin: ImagePoint = ImagePoint(ZERO, ZERO)
    }
}

public data class SettleTarget(
    public val offset: ImagePoint,
    public val dismiss: Boolean,
)

/** Pixel-space gesture model. Only the layer reads its visual translation, including overscroll. */
@Stable
public class ZoomGeometry(
    public val contentSize: ImagePoint,
    public val viewport: ImagePoint,
    private val limit: Float = MAX_ZOOM,
) {
    public val center: ImagePoint = viewport * HALF
    public val fitted: ImagePoint = fit(contentSize, viewport)
    public var scale: Float by mutableFloatStateOf(FIT)
        private set
    public var offset: ImagePoint by mutableStateOf(ImagePoint.Origin)
        private set
    public var dismissal: Float by mutableFloatStateOf(ZERO)
        private set
    private var stretch by mutableStateOf(ImagePoint.Origin)
    public val translation: ImagePoint get() = offset + stretch + ImagePoint(ZERO, dismissal)
    public val backdropAlpha: Float
        get() = (FIT - abs(dismissal) / viewport.y.coerceAtLeast(FIT)).coerceIn(ZERO, FIT)

    private fun validZoom(zoom: Float): Boolean = zoom.isFinite() && zoom > ZERO

    public fun onGesture(
        centroid: ImagePoint,
        pan: ImagePoint,
        zoom: Float,
    ) {
        if (fitted == ImagePoint.Origin) return
        if (!centroid.finite || !pan.finite || !validZoom(zoom)) return
        if (scale == FIT && zoom == FIT) {
            dismissal = (dismissal + pan.y).coerceIn(-viewport.y, viewport.y)
            return
        }
        val next = (scale * zoom).coerceIn(FIT, limit)
        val proposed = anchoredOffset(centroid, next) + pan
        if (!proposed.finite) return
        dismissal = ZERO
        scale = next
        offset = clamp(proposed)
        stretch = if (zoom == FIT && next > FIT) rubberBand(proposed - offset) else ImagePoint.Origin
    }

    private fun anchoredOffset(
        centroid: ImagePoint,
        next: Float,
    ): ImagePoint {
        // Pinch from the displayed image. Plain pans must not feed rubber-band stretch back into the drag.
        if (next == scale) return offset
        val relative = centroid - center
        return relative + (translation - relative) * (next / scale)
    }

    public fun doubleTap(point: ImagePoint) {
        if (!point.finite) return
        val next = if (scale == FIT) DOUBLE_TAP else FIT
        dismissal = ZERO
        stretch = ImagePoint.Origin
        if (next == FIT) {
            scale = FIT
            offset = ImagePoint.Origin
        } else {
            onGesture(point, ImagePoint.Origin, next)
        }
    }

    public fun clamp(proposed: ImagePoint): ImagePoint {
        val limitX = ((fitted.x * scale - viewport.x) * HALF).coerceAtLeast(ZERO)
        val limitY = ((fitted.y * scale - viewport.y) * HALF).coerceAtLeast(ZERO)
        return ImagePoint(
            if (limitX == ZERO) ZERO else proposed.x.coerceIn(-limitX, limitX),
            if (limitY == ZERO) ZERO else proposed.y.coerceIn(-limitY, limitY),
        )
    }

    /** Predict a bounded destination without changing the layer while an animation starts. */
    public fun settle(velocity: ImagePoint): SettleTarget {
        val delta = if (velocity.finite) velocity * FLING_SECONDS else ImagePoint.Origin
        if (scale > FIT) return SettleTarget(clamp(offset + delta), false)
        val projected = dismissal + delta.y
        val dismiss = dismissal != ZERO && abs(projected) >= viewport.y * DISMISS_FRACTION
        val target = if (projected < ZERO) -viewport.y else viewport.y
        return SettleTarget(if (dismiss) ImagePoint(ZERO, target) else ImagePoint.Origin, dismiss)
    }

    public fun finish(target: SettleTarget) {
        stretch = ImagePoint.Origin
        dismissal = if (target.dismiss) target.offset.y else ZERO
        offset = if (target.dismiss) ImagePoint.Origin else clamp(target.offset)
    }

    private fun rubberBand(excess: ImagePoint): ImagePoint {
        fun ease(px: Float): Float = px * STRETCH_LIMIT / (STRETCH_LIMIT + abs(px))
        return ImagePoint(ease(excess.x), ease(excess.y))
    }

    public companion object {
        /** What a viewer allows that does not ask for more. */
        public const val MAX_ZOOM: Float = 3f

        private const val ZERO = 0f
        private const val HALF = 0.5f
        private const val FIT = 1f
        private const val DOUBLE_TAP = 2f
        private const val FLING_SECONDS = 0.16f
        private const val DISMISS_FRACTION = 0.22f
        private const val STRETCH_LIMIT = 18f

        private fun fit(
            source: ImagePoint,
            frame: ImagePoint,
        ): ImagePoint {
            if (source.x <= ZERO || source.y <= ZERO || !source.finite) return ImagePoint.Origin
            if (frame.x <= ZERO || frame.y <= ZERO || !frame.finite) return ImagePoint.Origin
            val factor = min(frame.x / source.x, frame.y / source.y)
            return source * factor.coerceAtLeast(ZERO)
        }
    }
}
