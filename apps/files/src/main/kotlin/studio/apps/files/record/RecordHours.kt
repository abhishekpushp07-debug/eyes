package studio.apps.files.record

import studio.script.model.story.RecordKind.Form

/** Where a register lies on its hours, from zero at the left edge to one at the right. It only measures. */
internal class RecordHours(
    val line: RecordLine,
    val form: Form,
) {
    private val first = line.hours.first
    private val length = line.hours.last - first

    /** The hours that are written out: whole steps of the clock, few enough for a small phone in large type. */
    val marks: List<Int> =
        (STEPS.asSequence().map { it * HOUR } + generateSequence(DAY) { it + DAY })
            .map { step -> (first + step - ONE) / step * step..line.hours.last step step }
            .first { it.count() <= MARKS }
            .toList()

    /** Each name has a lane of its own while there are few of them. Otherwise all share one, and the rows say the names. */
    val lanes: List<String> =
        if (form == Form.BLOCKS) {
            line.blocks
                .map { it.name }
                .distinct()
                .takeIf { it.size <= LANES }
                .orEmpty()
        } else {
            emptyList()
        }

    /** What the top of the drawing stands for. A battery is full at a hundred, steps are measured by their highest bar. */
    private val top = maxOf(line.highest, if (form == Form.LINE) FULL else ONE)

    /** As wide as the time from one row to the next usually is. */
    val bar: Float = line.step.toFloat() / length

    fun place(minute: Int): Float = (minute - first).toFloat() / length

    /** How high a row stands, or null when it says no number. */
    fun height(point: RecordLine.Point): Float? = point.value?.let { it.toFloat() / top }

    /** The row a finger means, both ways from zero to one. In a lane it can only mean a row of that lane. */
    fun row(
        across: Float,
        down: Float,
    ): Int? {
        val lane = lanes.getOrNull(minOf((down * lanes.size).toInt(), lanes.lastIndex))
        return line.nearest(first + (across * length).toInt(), lane)?.row
    }

    private companion object {
        const val ONE = 1
        const val HOUR = 60
        const val DAY = 1_440
        const val FULL = 100
        const val MARKS = 5
        const val LANES = 5

        @Suppress("MagicNumber") // Hours, the way a clock is divided.
        val STEPS = listOf(1, 2, 3, 6, 12)
    }
}
