package studio.surfaces.timeline

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/** Draws the times on the rail and the words beside the threads. All of them were laid out before. */
internal class WordPainter(
    private val style: NightStyle,
    private val columns: NightColumns,
    private val words: NightWords,
    private val alone: Boolean,
) {
    /** Times fall with the threads. The day stands at the top and is written anew where midnight passes. */
    fun DrawScope.rail(
        axis: LaneAxis,
        line: Double,
    ) {
        val step = axis.tick(line)
        val fine = axis.tickInk(line).toFloat()
        val under = (line * PINNED).dp.toPx()
        var minute = ceil(axis.top / step) * step
        while (minute <= axis.bottom) {
            val y = (axis.y(minute) * density).toFloat()
            val midnight = minute.mod(DAY) == MIDNIGHT
            val large = midnight || minute.mod((step * COARSER).toDouble()) == MIDNIGHT || step > QUARTER
            if (midnight) dayLine(y)
            val text = if (midnight) words.day(minute) else words.clock(minute)
            if (y > under) time(text, y, if (midnight) style.loud else style.quiet, if (large) SOLID else fine)
            minute += step
        }
        time(words.day(axis.top), minOf(under / HALF, nextDay(axis) - under / HALF), style.loud, SOLID)
    }

    private fun DrawScope.nextDay(axis: LaneAxis): Float {
        val y = axis.y(ceil(axis.top / DAY) * DAY) * density
        return if (y < size.height) y.toFloat() else size.height
    }

    private fun DrawScope.dayLine(y: Float) {
        val left = (columns.rail - BESIDE).dp.toPx()
        drawLine(style.inks.bare, Offset(left, y), Offset(size.width, y), HAIR.dp.toPx(), alpha = DAY_INK)
    }

    private fun DrawScope.time(
        text: TextLayoutResult,
        y: Float,
        color: Color,
        ink: Float,
    ) {
        val left = (columns.rail - BESIDE).dp.toPx() - text.size.width
        drawText(text, color, Offset(left, y - text.size.height / HALF), ink)
    }

    fun DrawScope.captions(
        strand: Strand,
        column: Int,
        spot: ThreadSpot,
    ) {
        val left = columns.words(column).dp.toPx()
        for (caption in strand.captions) {
            val y = ((caption.y - spot.shift) * density).toFloat()
            if (y > -OUTSIDE.dp.toPx() && y < size.height + OUTSIDE.dp.toPx()) {
                caption(caption, Offset(left, y), spot.ink * caption.ink.toFloat())
            }
        }
    }

    private fun DrawScope.caption(
        caption: Caption,
        at: Offset,
        ink: Float,
    ) {
        val other = caption.other
        val own = if (caption.side == Side.SECOND) style.inks.second else style.plain
        if (other != null) {
            val upper = words.place(caption.thing.index)
            drawText(upper, style.plain, at.copy(y = at.y - upper.size.height), ink)
            drawText(words.place(other.index), style.inks.second, at, ink)
            return
        }
        val title = words.tall(caption.thing.index).takeIf { caption.tall } ?: words.title(caption.thing.index)
        val clock = words.clock(caption.thing.from)
        val top = at.y - (title.size.height + clock.size.height) / HALF
        drawText(title, own, at.copy(y = top), ink)
        times(caption.thing, clock, at.copy(y = top + title.size.height), ink)
    }

    /** `21:07`, or `21:07 – 21:40` for a stay, and the place where there is room for it. */
    private fun DrawScope.times(
        thing: Thing,
        clock: TextLayoutResult,
        at: Offset,
        ink: Float,
    ) {
        var x = at.x
        val space = SPACE.dp.toPx()

        fun next(text: TextLayoutResult) {
            drawText(text, style.quiet, at.copy(x = x), ink)
            x += text.size.width + space
        }
        next(clock)
        if (thing.to > thing.from) {
            val end = words.clock(thing.to)
            // A narrow column shows when it began. The stroke shows how long it lasts.
            if (x + words.dash.size.width + space + end.size.width <= at.x + words.width + OVER.dp.toPx()) {
                next(words.dash)
                next(end)
            }
        }
        if (alone && thing.note.place != null) {
            x += space
            next(words.under(thing.index))
        }
    }

    private companion object {
        const val DAY = 1_440.0
        const val MIDNIGHT = 0.0
        const val QUARTER = 15
        const val COARSER = 2
        const val PINNED = 1.5
        const val BESIDE = 10.0
        const val HALF = 2f
        const val HAIR = 1f
        const val SOLID = 1f
        const val DAY_INK = 0.5f
        const val OUTSIDE = 40f
        const val SPACE = 3f
        const val OVER = 6f
    }
}
