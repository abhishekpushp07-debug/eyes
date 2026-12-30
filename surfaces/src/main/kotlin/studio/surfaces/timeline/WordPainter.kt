package studio.surfaces.timeline

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlin.math.abs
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
            val text = if (midnight) words.day(minute) else words.clock(minute)
            if (y > under) time(text, y, if (midnight) style.loud else style.quiet, if (large) SOLID else fine)
            minute += step
        }
        time(words.day(axis.top), minOf(under / HALF, midnight(axis) - under / HALF), style.loud, SOLID)
    }

    /** The next midnight on the screen in px, or the lower edge. */
    private fun DrawScope.midnight(axis: LaneAxis): Float {
        val y = axis.y(ceil(axis.top / DAY) * DAY) * density
        return if (y < size.height) y.toFloat() else size.height
    }

    /** A new day crosses all threads, but it stops before words and goes on behind them. */
    fun DrawScope.dayLine(
        axis: LaneAxis,
        threads: List<HungThread>,
    ) {
        val y = midnight(axis)
        if (y >= size.height) return
        val clear = CLEAR.dp.toPx()
        var from = (columns.rail - BESIDE).dp.toPx() + clear
        for (hung in threads) {
            val left = columns.words(hung.column).dp.toPx() - clear
            // Where a silence is held the number stands among its words.
            if (hung.words <= START) {
                line(from, left, y)
                from = left + words.width
            }
            for (caption in hung.captions.filter { abs(y(it, hung.spot) - y) < high(it) / HALF + clear }) {
                line(from, left, y)
                from = maxOf(from, left + clear * HALF + reach(caption))
            }
        }
        line(from, size.width, y)
    }

    private fun DrawScope.line(
        from: Float,
        to: Float,
        y: Float,
    ) {
        if (to > from) drawLine(style.inks.bare, Offset(from, y), Offset(to, y), HAIR.dp.toPx(), alpha = DAY_INK)
    }

    private fun DrawScope.time(
        text: TextLayoutResult,
        y: Float,
        color: Color,
        ink: Float,
    ) {
        val left = (columns.rail - BESIDE).dp.toPx() - text.size.width
        write(text, color, Offset(left, y - text.size.height / HALF), ink, style.inks.ground)
    }

    private fun DrawScope.y(
        caption: Caption,
        spot: ThreadSpot,
    ): Float = ((caption.y - spot.shift) * density).toFloat()

    fun DrawScope.captions(hung: HungThread) {
        if (hung.words <= START) return
        val left = columns.words(hung.column).dp.toPx()
        for (caption in hung.captions) {
            val y = y(caption, hung.spot)
            if (y > -OUTSIDE.dp.toPx() && y < size.height + OUTSIDE.dp.toPx()) {
                caption(caption, Offset(left, y), hung.words * caption.ink.toFloat())
            }
        }
    }

    private fun title(caption: Caption): TextLayoutResult =
        if (caption.tall) words.tall(caption.thing.index) else words.title(caption.thing.index)

    private fun high(caption: Caption): Int =
        caption.other?.let { words.place(it.index).size.height * PAIR }
            ?: (title(caption).size.height + words.dash.size.height)

    private fun DrawScope.reach(caption: Caption): Int {
        caption.other?.let { other ->
            return listOf(caption.thing, other).maxOf { words.place(it.index).size.width }
        }
        val times = times(caption).sumOf { it.size.width + SPACE.dp.roundToPx() }
        return maxOf(title(caption).size.width, times)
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
            write(upper, style.plain, at.copy(y = at.y - upper.size.height), ink, style.inks.ground)
            write(words.place(other.index), style.inks.second, at, ink, style.inks.ground)
            return
        }
        val title = title(caption)
        val top = at.y - (title.size.height + words.dash.size.height) / HALF
        write(title, own, at.copy(y = top), ink, style.inks.ground)
        var x = at.x
        for (text in times(caption)) {
            write(text, style.quiet, Offset(x, top + title.size.height), ink, style.inks.ground)
            x += text.size.width + SPACE.dp.toPx()
        }
    }

    /** `21:07`, or `21:07 – 21:40` for a stay, and the place where there is room for it. */
    private fun DrawScope.times(caption: Caption): List<TextLayoutResult> {
        val thing = caption.thing
        val place = if (alone && thing.note.place != null) listOf(words.under(thing.index)) else emptyList()
        if (!thing.isSure) return listOf(words.about(caption.minute, thing.fact.lasts)) + place
        val clock = words.clock(caption.minute)
        if (thing.to == thing.from) return listOf(clock) + place
        val stay = listOf(clock, words.dash, words.clock(caption.minute + thing.to - thing.from))
        // A narrow column shows when it began. The stroke shows how long it lasts.
        val fits = stay.sumOf { it.size.width } + SPACE.dp.toPx() * HALF <= words.width + OVER.dp.toPx()
        return (if (fits) stay else listOf(clock)) + place
    }

    private companion object {
        const val DAY = 1_440.0
        const val MIDNIGHT = 0.0
        const val QUARTER = 15
        const val COARSER = 2
        const val PINNED = 1.5
        const val BESIDE = 10.0
        const val HALF = 2f
        const val SOLID = 1f
        const val DAY_INK = 0.5f
        const val OUTSIDE = 40f
        const val SPACE = 3f
        const val OVER = 6f
        const val PAIR = 2
        const val START = 0f
        const val CLEAR = 6f
    }
}
