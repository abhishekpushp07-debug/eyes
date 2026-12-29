package studio.surfaces.clock

/** One attempt. Indices identify the touched statement even when several times coincide. */
internal class ClockLanes<T : Any>(
    val model: ClockModel<T>,
    private val allowRow: Boolean,
    private val allowTime: Boolean,
) {
    data class Hit(val lane: Int, val index: Int)
    sealed interface Answer<out T>
    data class Row<T>(val target: T) : Answer<T>
    data class Time(val from: Long, val to: Long) : Answer<Nothing>

    private fun Hit.mark() = model.lanes.getOrNull(lane)?.statements?.getOrNull(index)

    var first: Hit? = null
        private set
    var second: Hit? = null
        private set
    var answer: Answer<T>? = null
        private set
    private var locked = false

    fun pickRow(at: Hit): Boolean {
        if (locked || !allowRow) return false
        val row = at.mark()?.row ?: return false
        first = at
        second = null
        answer = Row(row)
        return true
    }

    fun tapDot(at: Hit): Boolean {
        if (locked || !allowTime) return false
        val end = at.mark()?.takeIf { it.dot }?.minutes?.from ?: return false
        val start = first?.mark()?.minutes?.from
        if (start == null || answer != null) {
            first = at
            second = null
            answer = null
        } else {
            second = at
            answer = Time(minOf(start, end), maxOf(start, end))
        }
        return true
    }

    /** Called only after host confirmation. A definite refusal leaves the selection editable. */
    fun submit(shown: Answer<T>, send: (Answer<T>) -> Boolean): Boolean {
        if (locked || shown !== answer) return false
        locked = true
        val accepted = send(shown)
        locked = accepted
        return accepted
    }

    /** Set once per pan or zoom. The draw pass uses one axis and emits no relationship hints. */
    class Axis(private val leftMinute: Double, private val pixelsPerMinute: Double) {
        init { require(leftMinute.isFinite() && pixelsPerMinute.isFinite() && pixelsPerMinute > 0) }

        fun x(minute: Long) = (minute - leftMinute) * pixelsPerMinute
    }

    fun draw(
        axis: Axis,
        dot: (Int, Int, Double, Boolean) -> Unit,
        bar: (Int, Int, Double, Double, Boolean) -> Unit,
    ) {
        for (lane in model.lanes.indices) {
            val marks = model.lanes[lane].statements
            for (index in marks.indices) {
                val mark = marks[index]
                val selected = first?.let { it.lane == lane && it.index == index } == true ||
                    second?.let { it.lane == lane && it.index == index } == true
                val x = axis.x(mark.minutes.from)
                if (mark.dot) dot(lane, index, x, selected)
                else bar(lane, index, x, axis.x(mark.minutes.to), selected)
            }
        }
    }
}
