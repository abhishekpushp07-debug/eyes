package studio.surfaces.tool

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/** One fixed image transform. Input and center are viewport pixels. Focus and lift use source pixels. */
internal class LoupeState(
    val viewport: Size,
    private val image: Rect,
    private val scale: Float,
    radius: Float,
    private val gap: Float,
) {
    private val bounds = image.intersect(Rect(Offset.Zero, viewport))
    val lensScale = 2f * scale
    val sourceSize = Size(image.width / scale, image.height / scale)
    val radius = minOf(radius, viewport.width / 2f, (viewport.height / 2f - gap) / 2f)
    private val right = viewport.width - this.radius

    init {
        require(viewport.width.isFinite() && viewport.height.isFinite())
        require(image.width.isFinite() && image.height.isFinite() && !bounds.isEmpty)
        require(scale > 0f && lensScale.isFinite())
        require(sourceSize.width.isFinite() && sourceSize.height.isFinite() && !sourceSize.isEmpty())
        require(radius.isFinite() && this.radius > 0f && gap > 0f)
    }

    var focus = Offset.Unspecified
        private set
    var center = Offset.Unspecified
        private set
    val visible get() = focus != Offset.Unspecified

    private fun inside(at: Offset) =
        at.x in bounds.left..bounds.right && at.y in bounds.top..bounds.bottom

    fun normalized(point: Offset): Offset {
        if (point.x !in 0f..sourceSize.width || point.y !in 0f..sourceSize.height) return Offset.Unspecified
        return Offset(point.x / sourceSize.width, point.y / sourceSize.height)
    }

    fun tap(at: Offset): Offset =
        if (!visible && inside(at)) (at - image.topLeft) / scale else Offset.Unspecified

    /** Called only after the host recognizes the hold. */
    fun press(at: Offset) {
        cancel()
        if (inside(at)) place(at)
    }

    fun drag(to: Offset) {
        if (!visible || !to.x.isFinite() || !to.y.isFinite()) return
        place(Offset(to.x.coerceIn(bounds.left, bounds.right), to.y.coerceIn(bounds.top, bounds.bottom)))
    }

    private fun place(point: Offset) {
        focus = (point - image.topLeft) / scale
        val distance = radius + gap
        val y = if (point.y >= radius + distance) point.y - distance else point.y + distance
        center = Offset(point.x.coerceIn(radius, right), y)
    }

    fun lift(): Offset {
        val target = focus
        cancel()
        return target
    }

    fun cancel() {
        focus = Offset.Unspecified
        center = Offset.Unspecified
    }
}
