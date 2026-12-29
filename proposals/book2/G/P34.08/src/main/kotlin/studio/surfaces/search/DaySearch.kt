package studio.surfaces.search

import java.time.YearMonth

/** Any-year mode. Supply revealed date keys in append order with one row per original field. */
internal class DaySearch<T : Any>(revealed: List<Hit<T>>) {
    enum class Source { MESSAGE, PIN, PAPER_LINE, INFO }

    class Row<T : Any>(val source: Source, val label: String, val text: String, val target: T) {
        init {
            require(label.isNotBlank())
        }
    }

    class Hit<T : Any>(val day: Int, val month: Int?, val year: Int?, val row: Row<T>) {
        init {
            require(day in 1..31)
            require(year == null || month != null && year in 1..9999)
            require(month == null || month in 1..12 && YearMonth.of(year ?: 2000, month).isValidDay(day))
        }
    }

    class Group<T : Any>(val year: Int?, val rows: List<Row<T>>)

    // DateIndex visits the most recent posting first within each year.
    private val dates = revealed.asReversed().groupBy { it.month to it.day }
    val months = buildList { addAll(dates.keys.mapNotNull { it.first }.distinct().sorted()) }

    fun days(month: Int): List<Int> = buildList {
        for ((m, day) in dates.keys) if (m == month) add(day)
        sort()
    }

    fun groups(day: Int, month: Int): List<Group<T>> = buildList {
        val exact = dates[month to day] ?: return@buildList
        val matches = exact.groupBy { it.year }
        for (year in matches.keys.filterNotNull().sorted()) {
            add(Group(year, buildList { for (hit in matches.getValue(year)) add(hit.row) }))
        }
        val shown = exact.mapTo(mutableSetOf()) { it.row.target }
        val yearless = buildList {
            for (hit in matches[null].orEmpty()) add(hit.row)
            for (hit in dates[null to day].orEmpty()) if (shown.add(hit.row.target)) add(hit.row)
        }
        if (yearless.isNotEmpty()) add(Group(null, yearless))
    }

    /** Use the live projection and wheel values for the ordinary open, answer or pin action. */
    fun route(day: Int, month: Int, shown: Row<T>, perform: (T) -> Boolean): Boolean {
        if (groups(day, month).none { group -> group.rows.any { it === shown } }) return false
        return perform(shown.target)
    }
}
