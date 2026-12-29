package studio.script.compiler.bind

import studio.kernel.StoryInstant
import studio.script.compiler.bind.ClockLanesBinding as Clock

/** Bind once per visibility path. From alone means a dot. An explicit end denotes a range. */
internal object ClockAnswerLaneBinding {
    data class LogRow(val from: StoryInstant? = null, val to: StoryInstant? = null)
    data class Log(val epochDay: Long, val rows: List<LogRow>)
    data class Counts(val dots: Int, val bars: Int, val listOnly: List<Int>)
    data class Report(val counts: List<Counts>, val answerLane: Int?, val binding: Clock.Result)

    fun bind(
        lanes: List<Clock.Request>,
        answerOn: Clock.Source?,
        options: List<List<Clock.Target>>,
        logs: Map<Clock.Source, Log>,
        days: Boolean = false,
        other: (Clock.Source) -> List<Clock.Mark>? = { null },
    ): Report {
        val ordered = lanes.toList()
        val index = answerOn?.let { source -> ordered.indices.singleOrNull { ordered[it].source == source } }
        val counts = mutableListOf<Counts>()
        fun error(code: String) = Report(counts.toList(), index, Clock.Invalid(code))
        if (lanes.size > 4) return error("BIND_CLOCK_TOO_MANY_LANES")
        if (answerOn != null && index == null) return error("BIND_CLOCK_WRONG_LANE")
        val targets = options.flatten()
        if (answerOn != null && targets.any { it is Clock.Row && it.source != answerOn }) {
            return error("BIND_CLOCK_WRONG_LANE")
        }

        val resolved = mutableMapOf<Clock.Source, List<Clock.Mark>>()
        val summaries = mutableMapOf<Clock.Source, Counts>()
        for ((source) in ordered) {
            counts += summaries.getOrPut(source) {
                val listOnly = mutableListOf<Int>()
                val marks = if (source.kind != Clock.Kind.LOG) other(source).orEmpty().toList() else buildList {
                    val log = logs[source] ?: return@buildList
                    log.rows.forEachIndexed { i, row ->
                        val start = row.from
                        val end = row.to
                        if (start == null) {
                            if (end != null) return error("BIND_LOG_RANGE")
                            listOnly.add(i + 1)
                        } else {
                            if (start.epochMinute.floorDiv(1440L) != log.epochDay ||
                                end != null && (end <= start || end.epochMinute.floorDiv(1440L) != log.epochDay)
                            ) return error("BIND_LOG_RANGE")
                            add(Clock.Mark(i + 1, start, end ?: start))
                        }
                    }
                }
                resolved[source] = marks
                val dots = marks.count { it.from == it.to }
                Counts(dots, marks.size - dots, listOnly.toList())
            }
        }
        val bound = Clock.bind(ordered, targets, days, resolved::get)
        if (bound is Clock.Bound && index != null) {
            val dots = bound.lanes[index].marks.filter { it.from == it.to }.map { it.from }.toSet()
            if (targets.any { it is Clock.Time && (it.from !in dots || it.to !in dots) }) {
                return error("BIND_CLOCK_WRONG_LANE")
            }
        }
        return Report(counts.toList(), index, bound)
    }
}
