package android.graphics

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.BasicStroke
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage

object Color {
    const val WHITE = -1
    const val TRANSPARENT = 0
    @JvmStatic fun rgb(red: Int, green: Int, blue: Int) = java.awt.Color(red, green, blue).rgb
    @JvmStatic fun parseColor(text: String) = java.lang.Long.decode(text).toInt() or (0xFF shl 24)
}

class RectF(var left: Float = 0f, var top: Float = 0f, var right: Float = 0f, var bottom: Float = 0f) {
    fun centerX() = (left + right) / 2
    fun centerY() = (top + bottom) / 2
}

class Path {
    internal val shape = Path2D.Float()

    enum class Direction { CW, CCW }

    fun moveTo(x: Float, y: Float) = shape.moveTo(x, y)
    fun lineTo(x: Float, y: Float) = shape.lineTo(x, y)
    fun close() = shape.closePath()
    fun addCircle(x: Float, y: Float, radius: Float, way: Direction) = shape.append(Ellipse2D.Float(x - radius, y - radius, 2 * radius, 2 * radius), false)
    fun addRect(left: Float, top: Float, right: Float, bottom: Float, way: Direction) = shape.append(Rectangle2D.Float(left, top, right - left, bottom - top), false)

    fun computeBounds(into: RectF, exact: Boolean) {
        val box = shape.bounds2D
        into.left = box.minX.toFloat()
        into.top = box.minY.toFloat()
        into.right = box.maxX.toFloat()
        into.bottom = box.maxY.toFloat()
    }
}

class Region() {
    private var area = Area()

    constructor(left: Int, top: Int, right: Int, bottom: Int) : this() {
        area = Area(java.awt.Rectangle(left, top, right - left, bottom - top))
    }

    fun setPath(path: Path, clip: Region): Boolean {
        area = Area(path.shape).apply { intersect(clip.area) }
        return !area.isEmpty
    }

    fun contains(x: Int, y: Int) = area.contains(x + 0.5, y + 0.5)
}

class Bitmap(val image: BufferedImage) {
    enum class Config { ARGB_8888 }

    companion object {
        @JvmStatic fun createBitmap(colors: IntArray, width: Int, height: Int, config: Config) = createBitmap(width, height, config).apply { image.setRGB(0, 0, width, height, colors, 0, width) }
        @JvmStatic fun createBitmap(width: Int, height: Int, config: Config) = Bitmap(BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB))
        @JvmStatic fun createBitmap(from: Bitmap, x: Int, y: Int, width: Int, height: Int) = Bitmap(from.image.getSubimage(x, y, width, height))
    }

    val width: Int get() = image.width
    val height: Int get() = image.height
    fun copy(config: Config, mutable: Boolean): Bitmap = this
    fun getPixels(to: IntArray, offset: Int, stride: Int, x: Int, y: Int, width: Int, height: Int) {
        image.getRGB(x, y, width, height, to, offset, stride)
    }
}

/** Pictures of a fixture, from their file. */
object BitmapFactory {
    @JvmStatic fun decodeFile(path: String) = Bitmap(org.jetbrains.skia.Image.makeFromEncoded(java.io.File(path).readBytes()).toComposeImageBitmap().toAwtImage())
}

class Paint(flags: Int = 0) {
    var color = 0
    var textSize = 12f
    var textAlign = Align.LEFT
    var strokeWidth = 0f
    var style = Style.FILL

    enum class Align { LEFT, CENTER, RIGHT }

    enum class Style { FILL, STROKE }

    companion object { const val ANTI_ALIAS_FLAG = 1 }
}

class Canvas(private val bitmap: Bitmap) {
    private val pen: Graphics2D = bitmap.image.createGraphics().apply { setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON) }

    private fun take(paint: Paint) {
        pen.color = java.awt.Color(paint.color, true)
        pen.stroke = BasicStroke(paint.strokeWidth)
    }

    fun drawColor(color: Int) {
        pen.color = java.awt.Color(color, true)
        pen.fillRect(0, 0, bitmap.image.width, bitmap.image.height)
    }

    fun drawPath(path: Path, paint: Paint) {
        take(paint)
        if (paint.style == Paint.Style.FILL) pen.fill(path.shape) else pen.draw(path.shape)
    }

    fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) = drawPath(Path().apply { addRect(left, top, right, bottom, Path.Direction.CW) }, paint)

    fun drawRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, paint: Paint) {
        val path = Path()
        path.shape.append(RoundRectangle2D.Float(left, top, right - left, bottom - top, 2 * rx, 2 * ry), false)
        drawPath(path, paint)
    }

    fun drawText(text: String, x: Float, y: Float, paint: Paint) {
        take(paint)
        pen.font = Font(Font.SANS_SERIF, Font.PLAIN, paint.textSize.toInt())
        val half = if (paint.textAlign == Paint.Align.CENTER) pen.fontMetrics.stringWidth(text) / 2f else 0f
        pen.drawString(text, x - half, y)
    }
}
