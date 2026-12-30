package studio.app.book3

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/**
 * One frame of the app, read while it is drawn: every line of text and every plain shape, where it stands on the glass and how
 * much of it is seen. So a movement is followed in numbers and a clock is read in figures, and no picture has to be believed.
 */
@Suppress("TooManyFunctions") // Each is a word in which a page is drawn.
internal class Glance private constructor(
    private val glass: Bitmap,
) : Canvas(glass) {
    /** [seen] is 1 for what stands there in full, and 0 under a black sheet. */
    data class Mark(
        val text: String?,
        val colour: Int,
        val place: RectF,
        val seen: Float,
    )

    private val drawn = mutableListOf<Mark>()
    val marks: List<Mark> get() = drawn
    val lines: List<Mark> get() = drawn.filter { it.text != null }

    /** Of the layers that are open now, by their depth. */
    private val strength = mutableMapOf<Int, Float>()

    override fun save(): Int = super.save().also { strength.remove(saveCount) }

    override fun saveLayer(
        bounds: RectF?,
        paint: Paint?,
    ): Int = super.saveLayer(bounds, paint).also { faded(paint) }

    override fun saveLayer(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        paint: Paint?,
    ): Int = super.saveLayer(left, top, right, bottom, paint).also { faded(paint) }

    private fun faded(paint: Paint?) {
        strength[saveCount] = (paint?.alpha ?: OPAQUE) / OPAQUE.toFloat()
    }

    override fun drawRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        paint: Paint,
    ) {
        super.drawRect(left, top, right, bottom, paint)
        shape(RectF(left, top, right, bottom), paint)
    }

    override fun drawRoundRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        rx: Float,
        ry: Float,
        paint: Paint,
    ) {
        super.drawRoundRect(left, top, right, bottom, rx, ry, paint)
        shape(RectF(left, top, right, bottom), paint)
    }

    /** What lies over a thing takes the light from it. */
    private fun shape(
        own: RectF,
        paint: Paint,
    ) {
        val mark = mark(null, own, paint)
        if (mark.seen <= NOTHING) return
        if (paint.shader == null) {
            val under = RectF(mark.place).apply { inset(-EDGE, -EDGE) }
            drawn.replaceAll { if (under.contains(it.place)) it.copy(seen = it.seen * (WHOLE - mark.seen)) else it }
        }
        drawn += mark
    }

    override fun drawText(
        text: String,
        x: Float,
        y: Float,
        paint: Paint,
    ) {
        super.drawText(text, x, y, paint)
        line(text, x, y, paint)
    }

    override fun drawText(
        text: String,
        start: Int,
        end: Int,
        x: Float,
        y: Float,
        paint: Paint,
    ) {
        super.drawText(text, start, end, x, y, paint)
        line(text.substring(start, end), x, y, paint)
    }

    override fun drawText(
        text: CharSequence,
        start: Int,
        end: Int,
        x: Float,
        y: Float,
        paint: Paint,
    ) {
        super.drawText(text, start, end, x, y, paint)
        line(text.substring(start, end), x, y, paint)
    }

    override fun drawText(
        text: CharArray,
        index: Int,
        count: Int,
        x: Float,
        y: Float,
        paint: Paint,
    ) {
        super.drawText(text, index, count, x, y, paint)
        line(String(text, index, count), x, y, paint)
    }

    @Suppress("LongParameterList") // As Android has it.
    override fun drawTextRun(
        text: CharSequence,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        x: Float,
        y: Float,
        isRtl: Boolean,
        paint: Paint,
    ) {
        super.drawTextRun(text, start, end, contextStart, contextEnd, x, y, isRtl, paint)
        line(text.substring(start, end), x, y, paint)
    }

    @Suppress("LongParameterList") // As Android has it.
    override fun drawTextRun(
        text: CharArray,
        index: Int,
        count: Int,
        contextIndex: Int,
        contextCount: Int,
        x: Float,
        y: Float,
        isRtl: Boolean,
        paint: Paint,
    ) {
        super.drawTextRun(text, index, count, contextIndex, contextCount, x, y, isRtl, paint)
        line(String(text, index, count), x, y, paint)
    }

    private fun line(
        text: String,
        x: Float,
        y: Float,
        paint: Paint,
    ) {
        drawn += mark(text, RectF(x, y + paint.ascent(), x + paint.measureText(text), y + paint.descent()), paint)
    }

    private fun mark(
        text: String?,
        own: RectF,
        paint: Paint,
    ): Mark {
        @Suppress("DEPRECATION") // It is right as long as nothing but this bitmap is drawn on.
        val place = RectF().also { Matrix().apply(::getMatrix).mapRect(it, own) }
        val layers = strength.filterKeys { it <= saveCount }.values.fold(WHOLE, Float::times)
        return Mark(text, paint.color, place, layers * paint.alpha / OPAQUE)
    }

    companion object {
        private const val OPAQUE = 255
        private const val WHOLE = 1f
        private const val NOTHING = 0f
        private const val EDGE = 1f

        /** [keep] gets the picture itself before it is thrown away. */
        fun at(
            view: View,
            keep: (Bitmap) -> Unit = {},
        ): Glance {
            val glass = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            return Glance(glass).also {
                view.draw(it)
                keep(glass)
                glass.recycle()
            }
        }
    }
}
