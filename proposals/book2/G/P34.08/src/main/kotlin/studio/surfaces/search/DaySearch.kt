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

    private var dates = emptyMap<Pair<Int?, Int>, List<Hit<T>>>()
    private var selected: Pair<Int, Int>? = null
    private var selecting: Any? = null
    private var rebuilding: Any? = null
    var displayed = emptyList<Group<T>>()
        private set
    var months = emptyList<Int>()
        private set

    init {
        replace { revealed }
    }

    /** Retire all actions before reading a replacement. A nested restore owns the newer projection. */
    fun replace(readRevealed: () -> List<Hit<T>>): Boolean {
        val ticket = Any()
        rebuilding = ticket
        useWindow()
        dates = emptyMap()
        months = emptyList()
        // DateIndex visits the most recent posting first within each year.
        val snapshot = readRevealed().asReversed().groupBy { it.month to it.day }
        if (rebuilding !== ticket) return false
        dates = snapshot
        months = buildList { addAll(dates.keys.mapNotNull { it.first }.distinct().sorted()) }
        rebuilding = null
        return true
    }

    fun days(month: Int): List<Int> = buildList {
        for ((m, day) in dates.keys) if (m == month) add(day)
        sort()
    }

    /** Retire the any-year rows on entering the one-day window. Keep the revealed postings. */
    fun useWindow() {
        selecting = null
        selected = null
        displayed = emptyList()
    }

    /** Select on each wheel change. A field can appear under more than one date. */
    fun groups(day: Int, month: Int): List<Group<T>> {
        if (rebuilding != null) return emptyList()
        val pair = month to day
        if (pair != selected) {
            useWindow()
            val ticket = Any()
            selecting = ticket
            // Location equality can reenter the host while suppressing duplicate bare days.
            val rows = groupRows(pair)
            if (selecting !== ticket) return emptyList()
            selecting = null
            displayed = rows
            selected = pair
        }
        return displayed
    }

    private fun groupRows(pair: Pair<Int, Int>): List<Group<T>> = buildList {
        val exact = dates[pair] ?: return@buildList
        val matches = exact.groupBy { it.year }
        for (year in matches.keys.filterNotNull().sorted()) {
            add(Group(year, buildList { for (hit in matches.getValue(year)) add(hit.row) }))
        }
        val shown = exact.mapTo(mutableSetOf()) { it.row.target }
        val yearless = buildList {
            for (hit in matches[null].orEmpty()) add(hit.row)
            for (hit in dates[null to pair.second].orEmpty()) if (shown.add(hit.row.target)) add(hit.row)
        }
        if (yearless.isNotEmpty()) add(Group(null, yearless))
    }

    /** Use live wheels with the exact group and row captured when rendering the action. */
    fun route(day: Int, month: Int, group: Group<T>, shown: Row<T>, perform: (T) -> Boolean): Boolean {
        if (selected != month to day || group !in displayed || shown !in group.rows) return false
        return perform(shown.target)
    }
}
