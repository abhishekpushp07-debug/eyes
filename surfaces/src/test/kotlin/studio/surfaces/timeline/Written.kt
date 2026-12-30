package studio.surfaces.timeline

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import kotlin.math.abs

/** Some letters on one line of the glass: [x] and [y] is where the line begins and what it stands on. */
internal data class Written(
    val words: String,
    val x: Float,
    val y: Float,
)

/**
 * A glass that remembers what is written on it. A picture proves no number: in one of 360 to 640 dp two digits are fewer
 * dots than may differ.
 */
internal class Pen(
    width: Int,
    height: Int,
) : Canvas(Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)) {
    private var end = NOWHERE
    var written = emptyList<Written>()
        private set

    /** What goes on right where the last letters ended is the same text in another type. */
    private fun write(
        words: String,
        x: Float,
        y: Float,
        paint: Paint,
    ) {
        val at = floatArrayOf(x, y).also { spot().mapPoints(it) }
        val last = written.lastOrNull()?.takeIf { it.y == at.last() && abs(at.first() - end) < NEAR }
        val next = words.filterNot { it == NOTHING }
        written =
            if (last == null) {
                written + Written(next, at.first(), at.last())
            } else {
                written.dropLast(ONE) + last.copy(words = last.words + next)
            }
        end = at.first() + paint.measureText(words)
    }

    @Suppress("DEPRECATION") // It is asked only on a phone without a graphics chip, and this is none.
    private fun spot() = Matrix().also(::getMatrix)

    override fun drawText(
        text: String,
        x: Float,
        y: Float,
        paint: Paint,
    ) {
        super.drawText(text, x, y, paint)
        write(text, x, y, paint)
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
        write(text.substring(start, end), x, y, paint)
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
        write(text.subSequence(start, end).toString(), x, y, paint)
    }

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
        write(String(text, index, count), x, y, paint)
    }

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
        write(text.subSequence(start, end).toString(), x, y, paint)
    }

    private companion object {
        const val ONE = 1
        const val NEAR = 1f
        const val NOWHERE = -1f

        /** Stands for the letters that an ellipsis swallowed. */
        const val NOTHING = '\uFEFF'
    }
}
