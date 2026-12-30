package studio.ui.phone.media

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity

public data class ViewerLayer(
    public val scale: Float,
    public val offset: ImagePoint,
    public val opacity: Float,
)

@Stable
public class ZoomState(
    public val contentSize: IntSize,
    public val viewport: IntSize,
    limit: Float = ZoomGeometry.MAX_ZOOM,
) {
    public val geometry: ZoomGeometry = ZoomGeometry(contentSize.asPoint(), viewport.asPoint(), limit)

    // Only the draw layer observes gestures. Geometry and paint share one source of truth.
    public val layer: ViewerLayer by derivedStateOf { snapshot() }

    public fun onGesture(
        centroid: Offset,
        pan: Offset,
        zoom: Float,
    ) {
        geometry.onGesture(centroid.asPoint(), pan.asPoint(), zoom)
    }

    public fun doubleTap(point: Offset) {
        geometry.doubleTap(point.asPoint())
    }

    public fun settle(velocity: Velocity): SettleTarget = geometry.settle(ImagePoint(velocity.x, velocity.y))

    public fun finish(target: SettleTarget) {
        geometry.finish(target)
    }

    private fun snapshot() = ViewerLayer(geometry.scale, geometry.translation, geometry.backdropAlpha)

    private fun Offset.asPoint() = ImagePoint(x, y)

    private fun IntSize.asPoint() = ImagePoint(width.toFloat(), height.toFloat())
}
