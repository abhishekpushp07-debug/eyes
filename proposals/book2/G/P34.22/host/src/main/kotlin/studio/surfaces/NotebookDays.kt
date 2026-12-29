package studio.surfaces

import androidx.compose.runtime.mutableStateOf
import studio.surfaces.search.DaySearch
import studio.surfaces.search.SearchSurface
import studio.surfaces.search.SearchTimeFilter

/** One lazy list for touch and speech. Late item requests cannot read a retired page. */
internal class NotebookPanel(
    groups: List<CaseA11y.DayGroup<*>>,
    private val current: () -> Boolean,
) {
    sealed interface Item
    class Heading(val text: String, val speak: () -> Boolean) : Item
    class Result(val row: ReadingSemantics.Row) : Item

    private val items = buildList {
        for (group in groups) {
            add(Heading(group.section.heading) { current() && group.section.speakHeading() })
            for (row in group.rows) add(Result(row))
        }
    }

    val size get() = if (current()) items.size else 0
    operator fun get(index: Int): Item? = if (current()) items.getOrNull(index) else null
}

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
    private val visible = mutableStateOf(NotebookPanel(emptyList()) { false })
    val panel get() = visible.value

    val groups: List<CaseA11y.DayGroup<T>>
        get() = if (surface.minimized || filter.window != null || committed.firstOrNull()?.section?.current() != true) {
            emptyList()
        } else committed

    private fun show(rows: List<CaseA11y.DayGroup<T>>) {
        committed = rows
        visible.value = NotebookPanel(rows) { rows.isNotEmpty() && groups === rows }
    }

    /** A delayed disposal belongs to the captured panel alone. Preserve wheels for restore. */
    fun withdraw(shown: NotebookPanel) {
        if (shown === panel) show(emptyList())
    }

    fun select(day: Int, month: Int) {
        if (surface.minimized || filter.window != null) return
        val selection = day to month
        wheels = selection
        committed = emptyList()
        val shown = filter.selectDate(day, month)
        if (wheels !== selection) return
        if (shown !== search.displayed || surface.minimized || filter.window != null) return show(emptyList())
        val sections = host.daySearch(search, dayOnly, year)
        val rows = host.dayPanel(sections, day, month) { row ->
            eligible(row).map { action ->
                CaseA11y.DayAction(action.label) { target ->
                    if (committed.isEmpty() || wheels !== selection || surface.minimized || filter.window != null) {
                        return@DayAction false
                    }
                    try {
                        action.perform(target)
                    } finally {
                        // A synchronous refresh already owns the next page, even after a refusal.
                        if (wheels === selection) show(emptyList())
                    }
                }
            }
        }
        // A formatter or eligibility check may already have installed a newer page, even for this date.
        if (wheels === selection) show(rows)
    }

    /** Withdraw visible and spoken results before the first read, including a rollback to no fields. */
    fun replace(readRevealed: () -> List<DaySearch.Hit<T>>): Boolean {
        if (filter.window != null) return false
        val installed = search.replace {
            show(emptyList())
            readRevealed()
        }
        if (installed) refresh()
        return installed
    }

    fun refresh() {
        wheels?.let { (day, month) -> select(day, month) }
    }

    fun restore() {
        if (filter.window != null) return
        surface.restore()
        refresh()
    }
}
