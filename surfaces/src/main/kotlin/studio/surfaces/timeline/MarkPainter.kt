package studio.surfaces.timeline

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** The bracket, what it bites into and, last, how long the silence is. */
internal class MarkPainter(
    private val style: NightStyle,
    private val columns: NightColumns,
    private val words: NightWords,
) {
    fun DrawScope.bracket(
        mark: SilenceMark,
        strands: Strands,
        hung: HungThread,
        marks: NightMarks,
    ) {
        fun y(minute: Double): Float = ((strands.height(minute) - hung.spot.shift) * density).toFloat()
        val now = mark.span(marks.grown)
        val (first, last) = y(mark.from) to y(mark.to)
        // In the first frame it is as high as a fingertip shows, and never longer than the silence.
        val least = STUB.dp.toPx()
        val top = maxOf(first, minOf(y(now.start), y(mark.at) - least))
        val foot = minOf(last, maxOf(y(now.endInclusive), y(mark.at) + least))
        others(top, foot, hung.spot.x, mark.nearness(marks.grown).toFloat())
        val spine = hung.spot.x - SPINE.dp.toPx()
        val color = style.inks.mark
        drawLine(color, Offset(spine, top), Offset(spine, foot), WIDE.dp.toPx(), StrokeCap.Round)
        for ((y, end) in listOf(top to first, foot to last)) {
            val tooth = if (y == end) SPINE + BITE else TOOTH
            drawLine(color, Offset(spine, y), Offset(spine + tooth.dp.toPx(), y), WIDE.dp.toPx(), StrokeCap.Round)
        }
        val said = mark.words(marks.grown).toFloat()
        if (said > NOTHING) says(mark, hung.column, first to last, y(mark.at).takeIf { marks.pressed }, said)
    }

    /** What the other threads hold in the same minutes lies in the same pale band. */
    private fun DrawScope.others(
        top: Float,
        foot: Float,
        from: Float,
        ink: Float,
    ) {
        val left = (columns.rail - BESIDE).dp.toPx()
        drawRect(style.inks.mark, Offset(left, top), Size(size.width - left, foot - top), alpha = BAND * ink)
    }

    /** The time stands level with the tooth, the thing that vouches beyond it, and the number in the silence. */
    private fun DrawScope.says(
        mark: SilenceMark,
        column: Int,
        ends: Pair<Float, Float>,
        finger: Float?,
        ink: Float,
    ) {
        val x = columns.words(column).dp.toPx()
        val (after, before) = mark.quiet.after to mark.quiet.before
        val number = words.length(mark.minutes, mark.quiet.isSure)
        val time = words.dash.size.height
        val room = ends.first + time / HALF to ends.second - time / HALF
        val top = numberTop(room, number.size.height.toFloat(), finger)
        val upper = words.tall(after.index)
        write(after.time(mark.from), style.inks.mark, Offset(x, room.first - time), ink, style.inks.ground)
        write(upper, style.plain, Offset(x, room.first - time - upper.size.height), ink, style.inks.ground)
        write(number, style.inks.mark, Offset(x, top), ink, style.inks.ground)
        val under = maxOf(room.second, top + number.size.height)
        write(before.time(mark.to), style.inks.mark, Offset(x, under), ink, style.inks.ground)
        write(words.tall(before.index), style.plain, Offset(x, under + time), ink, style.inks.ground)
    }

    private fun Thing.time(minute: Double) =
        Math.rint(minute).let { if (isSure) words.clock(it) else words.about(it, MOMENT) }

    /** In the middle of what can be seen of the silence, clear of the finger while it lies there. */
    private fun DrawScope.numberTop(
        room: Pair<Float, Float>,
        high: Float,
        finger: Float?,
    ): Float {
        val (from, to) = maxOf(room.first, NOTHING) to minOf(room.second, size.height)
        val middle = maxOf((from + to - high) / HALF, room.first)
        val clear = FINGER.dp.toPx()
        if (finger == null || abs(middle + high / HALF - finger) > clear) return middle
        val above = finger - clear - high / HALF
        val below = finger + clear - high / HALF
        return if (above >= from) {
            above
        } else if (below + high <= to) {
            below
        } else {
            middle
        }
    }

    private companion object {
        const val STUB = 7f
        const val MOMENT = 0
        const val SPINE = 13f
        const val BITE = 2f
        const val TOOTH = 5f
        const val WIDE = 2.5f
        const val BAND = 0.07f
        const val BESIDE = 4.0
        const val NOTHING = 0f
        const val HALF = 2f
    }
}
