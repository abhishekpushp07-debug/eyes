package studio.ui.phone.media

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity

public data class ViewerLayer(
    public val scale: Float,
    public val offset: ImagePoint,
    public val opacity: Float,
)

public class ZoomState(
    public val contentSize: IntSize,
    public val viewport: IntSize,
) {
    public val geometry: ZoomGeometry = ZoomGeometry(contentSize.asPoint(), viewport.asPoint())
    public var layer: ViewerLayer by mutableStateOf(snapshot())
        private set

    public fun onGesture(
        centroid: Offset,
        pan: Offset,
        zoom: Float,
    ) {
        geometry.onGesture(centroid.asPoint(), pan.asPoint(), zoom)
        layer = snapshot()
    }

    public fun doubleTap(point: Offset) {
        geometry.doubleTap(point.asPoint())
        layer = snapshot()
    }

    public fun settle(velocity: Velocity): SettleTarget = geometry.settle(ImagePoint(velocity.x, velocity.y))

    public fun finish(target: SettleTarget) {
        geometry.finish(target)
        layer = snapshot()
    }

    private fun snapshot() = ViewerLayer(geometry.scale, geometry.translation, geometry.backdropAlpha)

    private fun Offset.asPoint() = ImagePoint(x, y)

    private fun IntSize.asPoint() = ImagePoint(width.toFloat(), height.toFloat())
}
