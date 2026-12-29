package studio.apps.evidence.clip

import studio.ui.phone.media.ImagePoint
import studio.ui.phone.media.ZoomGeometry

// Source and viewport are oriented physical pixels. Scale is relative to a fitted picture.
internal class ClipZoom(source: ImagePoint, viewport: ImagePoint) {
    private val photo = ZoomGeometry(source, viewport)
    private val fit = photo.fitted
    private val limit = if (fit.finite && fit.x > 0f && fit.y > 0f) {
        minOf(3f, source.x / fit.x, source.y / fit.y)
    } else {
        0f
    }
    val scale: Float get() = minOf(limit, photo.scale)
    val offset: ImagePoint get() = photo.offset

    fun onGesture(centroid: ImagePoint, pan: ImagePoint, zoom: Float) {
        if (limit <= 1f || !zoom.isFinite() || zoom <= 0f || !centroid.finite || !pan.finite) return
        val next = (photo.scale * zoom).coerceIn(1f, limit)
        if (photo.scale == 1f && next == 1f) return
        photo.onGesture(centroid, pan, next / photo.scale)
        // Clip bounds are hard. Do not carry the photo viewer's drag stretch into another pinch.
        photo.finish(photo.settle(ImagePoint.Origin))
    }
}
