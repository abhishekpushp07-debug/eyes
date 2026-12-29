package studio.script.compiler.bind

internal object LiveAnchorBinding {
    // The compiler supplies every road, using stable episode line numbers and facts before each line.
    data class Line(
        val number: Int,
        val beginsStretch: Boolean,
        val questionOpenBefore: Boolean,
        val message: Boolean,
        val writtenMinute: Int? = null,
    )

    data class Anchor(val beforeLine: Int, val minute: Int, val notificationLine: Int)
    sealed interface Result
    data class Bound(val anchor: Anchor?) : Result
    data class Rejected(val code: String) : Result

    fun bind(targets: List<Int>, roads: Iterable<List<Line>>, storyHours: Boolean = false): Result {
        if (targets.isEmpty()) return Bound(null)
        val target = targets.singleOrNull() ?: return Rejected("BIND_ANCHOR_MULTIPLE")
        if (target <= 0) return Rejected("BIND_ANCHOR_LINE")
        var selected: Anchor? = null
        for (road in roads) {
            val start = road.indexOfFirst { it.number == target }
            if (start < 0 || start != road.indexOfLast { it.number == target }) {
                return Rejected("BIND_ANCHOR_LINE")
            }
            val line = road[start]
            val minute = line.writtenMinute ?: return Rejected("BIND_ANCHOR_NO_TIME")
            if (minute !in 0 until 24 * 60) return Rejected("BIND_ANCHOR_TIME")
            if (line.questionOpenBefore) return Rejected("BIND_ANCHOR_OPEN_QUESTION")
            if (!line.beginsStretch) return Rejected("BIND_ANCHOR_STRETCH")
            val first = road.asSequence().drop(start).firstOrNull { it.message }
            if (first == null || first.number <= 0) return Rejected("BIND_ANCHOR_NO_MESSAGE")
            val candidate = Anchor(target, minute, first.number)
            if (selected != null && selected != candidate) return Rejected("BIND_ANCHOR_CONDITIONAL")
            selected = candidate
        }
        if (selected == null) return Rejected("BIND_ANCHOR_LINE")
        return Bound(if (storyHours) selected else null)
    }
}
