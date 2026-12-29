package studio.script.compiler.bind

import java.time.YearMonth
import studio.script.model.DateRecognizer
import studio.script.compiler.bind.ClockLanesBinding as Clock

/** The report stays in the compiler. Only the query and answer mode travel to the player. */
internal object FoundArtifactBinding {
    data class Query(val day: Int, val month: Int, val deduction: Boolean)
    data class Report<T>(val query: Query?, val items: Map<String, List<T>>, val error: String?)

    private val date = Regex("""date\s*\(\s*([0-9]{1,2})\s*,\s*([0-9]{1,2})\s*\)""")

    /** Scan only openable fields at this question, in reveal order. Match DaySearch's first row per item. */
    fun <T : Any> revealedItems(
        recognizer: DateRecognizer,
        fields: List<Pair<T, String>>,
        day: Int,
        month: Int,
    ): List<T> {
        val years = sortedMapOf<Int, MutableSet<T>>()
        val yearless = linkedSetOf<T>()
        val bare = linkedSetOf<T>()
        for ((item, text) in fields.asReversed()) {
            recognizer.scan(text) { d, m, y ->
                if (d == day) when {
                    m == null -> bare.add(item)
                    m != month -> Unit
                    y == null -> yearless.add(item)
                    else -> years.getOrPut(y) { linkedSetOf() }.add(item)
                }
            }
        }
        if (years.isEmpty() && yearless.isEmpty()) return emptyList()
        val ordered = linkedSetOf<T>()
        for (items in years.values) ordered.addAll(items)
        ordered.addAll(yearless)
        ordered.addAll(bare)
        return ordered.toList()
    }

    /** Supply feasible successors in stable order and immutable reveal snapshots for each branch. */
    fun <S : Any, T : Any> bindReachable(
        artifact: String,
        atLeast: Int,
        options: List<Collection<T>>,
        entry: S,
        maxVisits: Int,
        atQuestion: (S) -> Boolean,
        successors: (S) -> List<S>,
        lookup: (S, Int, Int) -> Iterable<T>,
        intervals: Collection<Clock.Time> = emptyList(),
        marks: (S, T) -> Iterable<Clock.Mark> = { _, _ -> emptyList() },
    ): Report<T> {
        val paths = linkedMapOf<String, S>()
        val stack = ArrayDeque<Iterator<S>>()
        val edges = mutableListOf<Int>()
        var remaining = maxVisits
        var current = entry
        while (true) {
            // Never certify a prefix after a loop or a wide graph exhausts the budget.
            if (remaining-- <= 0) return Report(null, emptyMap(), "BIND_FOUND_INCOMPLETE")
            if (atQuestion(current)) {
                val key = if (edges.isEmpty()) "entry" else edges.joinToString("/")
                paths[key] = current
            } else {
                stack.addLast(successors(current).iterator())
                edges.add(-1)
            }
            while (stack.isNotEmpty() && !stack.last().hasNext()) {
                stack.removeLast()
                edges.removeLast()
            }
            if (stack.isEmpty()) break
            edges[edges.lastIndex]++
            current = stack.last().next()
        }
        val report = bind(artifact, atLeast, options, paths.mapValues { (_, state) ->
            { day, month -> lookup(state, day, month) }
        })
        val query = report.query ?: return report
        if (intervals.isEmpty()) return report
        if (intervals.any { it.from > it.to }) return report.copy(query = null, error = "BIND_CLOCK_RANGE")
        val endpoints = intervals.flatMap { listOf(it.from, it.to) }.toSet()
        for ((key, rows) in report.items) {
            // A range bar is readable but neither end is a selectable dot.
            val missing = endpoints.toMutableSet()
            val state = paths.getValue(key)
            for (row in rows) {
                for (mark in marks(state, row)) if (mark.from == mark.to) missing.remove(mark.from)
                if (missing.isEmpty()) break
            }
            if (missing.isNotEmpty()) return report.copy(query = null, error = "BIND_TIME_NOT_ON_AXIS")
        }
        return report.copy(query = query.copy(deduction = false))
    }

    /** Supply the revealed date lookup at the question boundary on each reachable path. */
    fun <T : Any> bind(
        artifact: String,
        atLeast: Int,
        options: List<Collection<T>>,
        paths: Map<String, (Int, Int) -> Iterable<T>>,
    ): Report<T> {
        val parts = date.matchEntire(artifact.trim())?.groupValues
            ?: return Report(null, emptyMap(), "BIND_FOUND_DATE")
        val day = parts[1].toInt()
        val month = parts[2].toInt()
        if (month !in 1..12 || !YearMonth.of(2000, month).isValidDay(day)) {
            return Report(null, emptyMap(), "BIND_FOUND_DATE")
        }
        if (atLeast < 1 || paths.isEmpty()) return Report(null, emptyMap(), "BIND_FOUND_TOO_FEW")
        val items = paths.mapValues { (_, lookup) -> lookup(day, month).distinct() }
        val targets = options.flatten().toSet()
        val error = when {
            items.values.any { it.size < atLeast } -> "BIND_FOUND_TOO_FEW"
            options.isEmpty() -> "BIND_FOUND_OPTIONS"
            items.values.any { !it.containsAll(targets) } -> "BIND_FOUND_TARGET"
            else -> null
        }
        val query = if (error == null) Query(day, month, targets.isEmpty()) else null
        return Report(query, items, error)
    }
}
