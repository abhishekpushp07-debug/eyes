package studio.apps.files.record

import studio.apps.files.log.LogEntry
import studio.kernel.StoryClock
import kotlin.math.abs

/**
 * A register on the hours of its day, ready to draw. It holds nothing that no row says: where the register is silent for
 * longer than it usually is, or where a row has no level, there is a gap.
 */
internal class RecordLine private constructor(
    /** In the order of the day, also when the register has the newest row on top. */
    val points: List<Point>,
) {
    /** One row. Minutes count from the midnight before the first row, so a row after the next midnight is 1,440 or more. */
    class Point(
        /** Counted from one as the table shows them, the way an answer names a row. */
        val row: Int,
        val minute: Int,
        val until: Int?,
        val value: Int?,
        val name: String,
    )

    /** Two levels that follow each other. */
    class Leg(
        val from: Point,
        val to: Point,
    ) {
        val charging: Boolean = checkNotNull(to.value) > checkNotNull(from.value)
    }

    /** One name for as long as the rows say it. A single row that names no end begins and ends in its own minute. */
    class Block(
        val name: String,
        val from: Int,
        val to: Int,
        val first: Point,
    )

    /** Minutes between two rows, as they usually are in this register. It is also how wide a bar is. */
    val step: Int =
        points
            .zipWithNext { one, next -> next.minute - one.minute }
            .filter { it > NONE }
            .sorted()
            .let { it.getOrNull(it.size / HALF) } ?: HOUR

    val legs: List<Leg> =
        points
            .zipWithNext()
            .filter { (one, next) -> one.value != null && next.value != null && next.follows(one.minute) }
            .map { (one, next) -> Leg(one, next) }

    val blocks: List<Block> = join()

    val highest: Int = points.maxOfOrNull { it.value ?: NONE } ?: NONE

    /** The whole day, or whole hours when the register runs on after midnight. */
    val hours: IntRange =
        maxOf(points.maxOfOrNull { it.until ?: it.minute } ?: NONE, DAY).let { last ->
            if (last == DAY) NONE..DAY else points.first().minute / HOUR * HOUR..(last + HOUR - ONE) / HOUR * HOUR
        }

    /** The row that a finger on this minute means, among all of them or among those with this [name]. */
    fun nearest(
        minute: Int,
        name: String? = null,
    ): Point? {
        val meant = if (name == null) points else points.filter { it.name == name }
        return meant.firstOrNull { it.until != null && minute in it.minute..it.until }
            ?: meant.minByOrNull { abs(it.minute - minute) }
    }

    private fun Point.follows(end: Int): Boolean = minute - end <= step * HALF

    private fun join(): List<Block> {
        val blocks = mutableListOf<Block>()
        var open = false
        for (point in points) {
            val last = blocks.lastOrNull()
            val on = last?.name == point.name && if (open) point.follows(last.to) else point.minute <= last.to
            val from =
                if (on) {
                    blocks.removeAt(
                        blocks.lastIndex,
                    )
                } else {
                    Block(point.name, point.minute, point.minute, point)
                }
            blocks.add(Block(point.name, from.from, maxOf(from.to, point.until ?: point.minute), from.first))
            open = point.until == null
        }
        return blocks
    }

    companion object {
        private const val NONE = 0
        private const val ONE = 1
        private const val HALF = 2
        private const val HOUR = 60
        private const val DAY = 1_440

        /** A level or a count that stands alone, with its unit: "81 %", "1,240 steps". Never one from the middle of a text. */
        private val number = Regex("""\s*(\p{Nd}+(?:,\p{Nd}+)*)\s*(?:%|\p{L}[\p{L}\p{M}]*)?\s*""")

        fun of(rows: List<LogEntry>): RecordLine {
            val numbered = rows.withIndex().toList()
            val back =
                numbered.zipWithNext().count { (one, next) ->
                    next.value.time.minuteOfDay <
                        one.value.time.minuteOfDay
                }
            // One step back in time is a midnight. When most of them go back, the newest row is on top.
            val newestFirst = back > ONE && back > rows.size / HALF
            var midnight = NONE
            var before = NONE
            val points =
                (if (newestFirst) numbered.asReversed() else numbered).map { (index, row) ->
                    val clock = row.time.minuteOfDay
                    if (clock < before) midnight += DAY
                    before = clock
                    row.point(index + ONE, midnight)
                }
            return RecordLine(points)
        }

        private fun LogEntry.point(
            number: Int,
            midnight: Int,
        ): Point {
            val minute = time.minuteOfDay + midnight
            val end = columns.firstNotNullOfOrNull { StoryClock.parse(it).getOrNull() }?.minuteOfDay?.plus(midnight)
            val until = end?.let { if (it < minute) it + DAY else it }
            return Point(number, minute, until, (columns + text).firstNotNullOfOrNull(::value), text)
        }

        private fun value(cell: String): Int? {
            val digits = number.matchEntire(cell)?.groupValues?.get(ONE) ?: return null
            return digits.filter(Char::isDigit).toIntOrNull()
        }
    }
}
