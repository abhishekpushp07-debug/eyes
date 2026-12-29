package studio.script.compiler.bind

import studio.kernel.StoryInstant

/** Resolve source selectors against the visible artifact catalogue before emitting clock lanes. */
internal object ClockLanesBinding {
    enum class Kind { LOG, DOC, MESSAGE, PIN, PHOTO_SENT, PHOTO_TAKEN }
    data class Source(val kind: Kind, val id: String)
    data class Request(val source: Source, val labelKey: String? = null)
    data class Mark(val row: Int?, val from: StoryInstant, val to: StoryInstant = from)
    sealed interface Target
    data class Row(val source: Source, val number: Int) : Target
    data class Time(val from: StoryInstant, val to: StoryInstant = from) : Target
    data class Lane(val request: Request, val marks: List<Mark>)
    sealed interface Result
    data class Invalid(val code: String) : Result
    class Bound(val lanes: List<Lane>, val targets: List<Target>) : Result

    fun bind(
        requests: List<Request>,
        targets: List<Target>,
        days: Boolean = false,
        resolve: (Source) -> List<Mark>?,
    ): Result {
        if (requests.size > 4) return Invalid("BIND_CLOCK_TOO_MANY_LANES")
        if (requests.isEmpty()) return Invalid("BIND_CLOCK_NO_LANES")
        val ordered = requests.toList()
        val answers = buildList { addAll(targets) }
        val rows = mutableSetOf<Row>()
        val dots = mutableSetOf<StoryInstant>()
        val resolved = mutableMapOf<Source, List<Mark>>()
        var day: Long? = null
        val lanes = buildList {
            for (request in ordered) {
                val source = request.source
                if (source.id.isBlank() || request.labelKey?.isBlank() == true) return Invalid("BIND_CLOCK_SOURCE")
                val marks = resolved.getOrPut(source) {
                    val found = resolve(source)
                    if (found.isNullOrEmpty()) return Invalid("BIND_CLOCK_NO_TIME")
                    buildList { addAll(found) }
                }
                val table = source.kind == Kind.LOG || source.kind == Kind.DOC
                if (!table && marks.size != 1) return Invalid("BIND_CLOCK_SOURCE")
                val seen = mutableSetOf<Int>()
                for ((number, from, to) in marks) {
                    if (to < from) return Invalid("BIND_CLOCK_RANGE")
                    if (table) {
                        if (number == null || number < 1 || !seen.add(number)) return Invalid("BIND_CLOCK_ROW")
                        rows.add(Row(source, number))
                    } else if (number != null || from != to) return Invalid("BIND_CLOCK_SOURCE")
                    if (from == to) dots.add(from)
                    if (day == null) day = from.epochMinute.floorDiv(1440L)
                    if (!days && (from.epochMinute.floorDiv(1440L) != day || to.epochMinute.floorDiv(1440L) != day)) {
                        return Invalid("BIND_CLOCK_SPAN")
                    }
                }
                add(Lane(request, marks))
            }
        }
        for (target in answers) when (target) {
            is Row -> if (target !in rows) return Invalid("BIND_ROW_NOT_ON_AXIS")
            is Time -> {
                if (target.from !in dots || target.to !in dots) return Invalid("BIND_TIME_NOT_ON_AXIS")
                if (target.from > target.to) return Invalid("BIND_CLOCK_RANGE")
            }
        }
        return Bound(lanes, answers)
    }
}
