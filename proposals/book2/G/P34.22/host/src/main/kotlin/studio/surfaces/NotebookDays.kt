package studio.surfaces

import studio.surfaces.search.DaySearch
import studio.surfaces.search.SearchSurface
import studio.surfaces.search.SearchTimeFilter

/** One any-year visit on the UI thread. Both renderers read the same committed wheel page. */
internal class NotebookDays<T : Any>(
    private val host: CaseA11y,
    private val surface: SearchSurface<*>,
    private val filter: SearchTimeFilter<*, *, T>,
    private val search: DaySearch<T>,
    private val dayOnly: String,
    private val year: (Int) -> String,
    private val eligible: (DaySearch.Row<T>) -> List<CaseA11y.DayAction<T>>,
) {
    private var wheels: Pair<Int, Int>? = null
    private var committed = emptyList<CaseA11y.DayGroup<T>>()

    val groups: List<CaseA11y.DayGroup<T>>
        get() = if (surface.minimized || committed.firstOrNull()?.section?.current() != true) {
            emptyList()
        } else committed

    fun select(day: Int, month: Int) {
        if (surface.minimized || filter.window != null) return
        val selection = day to month
        wheels = selection
        committed = emptyList()
        val shown = filter.selectDate(day, month)
        if (wheels !== selection || shown !== search.displayed || surface.minimized || filter.window != null) return
        val sections = host.daySearch(search, dayOnly, year)
        val rows = host.dayPanel(sections, day, month, eligible)
        // A formatter or eligibility check may already have installed a newer page, even for this date.
        if (wheels === selection) committed = rows
    }

    fun restore() {
        surface.restore()
        wheels?.let { (day, month) -> select(day, month) }
    }
}
