package studio.surfaces

import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import studio.engine.session.SessionState
import studio.surfaces.search.DaySearch
import studio.surfaces.search.SearchResults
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

internal class NotebookFields<T : Any>(
    val hits: List<DaySearch.Hit<T>>,
    val current: () -> Boolean = { true },
)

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
    private var visit: SearchResults? = null
    private var revealedFrame: SessionState? = null
    private var grant: (() -> Boolean)? = null
    private var committed = emptyList<CaseA11y.DayGroup<T>>()
    private val visible = mutableStateOf(NotebookPanel(emptyList()) { false })
    val panel get() = visible.value
    val anyYear get() = filter.window == null
    val minimized get() = surface.minimized || visit?.minimized == true
    val selection get() = wheels.takeIf { anyYear && !minimized && !stale() }
    val months get() = if (stale()) emptyList() else search.months
    fun days(month: Int) = if (stale()) emptyList() else search.days(month)

    fun boundTo(page: SearchResults): Boolean {
        val frame = revealedFrame ?: return false
        val check = grant ?: return false
        fun live() = visit === page && page.frames.value === frame && revealedFrame === frame && grant === check
        return live() && check() && live()
    }

    private fun readable() = visit?.let { it.visible(it.frames.value) && it.reading == null } != false
    private fun stale() = visit?.let { !boundTo(it) || !readable() } == true

    fun enter(page: SearchResults) {
        visit = page
        revealedFrame = null
        grant = null
        filter.useAnyYear()
        wheels = null
        show(emptyList())
        host.daySearch(search, dayOnly, year = year)
    }

    fun leave(nowMs: Long) {
        filter.useWindow(nowMs)
        visit = null
        grant = null
        revealedFrame = null
        wheels = null
        show(emptyList())
    }

    val groups: List<CaseA11y.DayGroup<T>>
        get() = if (!minimized && anyYear && !stale() && committed.firstOrNull()?.section?.current() == true) {
            committed
        } else emptyList()

    private fun show(rows: List<CaseA11y.DayGroup<T>>) {
        committed = rows
        visible.value = NotebookPanel(rows) { rows.isNotEmpty() && groups === rows }
    }

    /** A delayed disposal belongs to the captured panel alone. Preserve wheels for restore. */
    fun withdraw(shown: NotebookPanel) {
        if (shown === panel) show(emptyList())
    }

    fun select(day: Int, month: Int) {
        var owner = panel
        val previous = wheels
        fun owns(pick: Pair<Int, Int>?) = panel === owner && wheels === pick && !minimized && anyYear
        // Permission can synchronously dispose the panel or select a date, even the same date.
        if (!owns(previous) || stale() || !owns(previous)) return
        val selection = day to month
        wheels = selection
        committed = emptyList()
        val shown = filter.selectDate(day, month)
        fun ownsSelection() = owns(selection) && shown === search.displayed
        fun active() = ownsSelection() && !stale() && ownsSelection()
        if (!active()) {
            if (panel === owner && wheels === selection) show(emptyList())
            return
        }
        val sections = host.daySearch(search, dayOnly, ::active, year)
        val rows = host.dayPanel(sections, day, month) { row ->
            eligible(row).map { action ->
                CaseA11y.DayAction(action.label) { target ->
                    if (committed.isEmpty() || !active()) return@DayAction false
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
        if (active()) {
            show(rows)
            owner = panel
        }
    }

    /** After composition, reconcile just this visit. Hidden frames retire both wheels without a read. */
    suspend fun sync(
        page: SearchResults,
        frame: SessionState,
        shown: NotebookPanel,
        readRevealed: suspend (SessionState) -> NotebookFields<T>,
    ) {
        fun live() = anyYear && visit === page && page.frames.value === frame && panel === shown
        if (!live()) return
        if (revealedFrame === frame.takeIf { readable() } && grant?.invoke() != false) return
        // Keep the effect's key stable during suspension. No prior panel or wheel remains usable.
        grant = null
        revealedFrame = null
        committed = emptyList()
        search.replace { emptyList() }
        if (!readable()) return
        val fields = readRevealed(frame)
        currentCoroutineContext().ensureActive()
        if (live() && readable()) publish { fields }
    }

    /** Withdraw visible and spoken results before the first read, including a rollback to no fields. */
    fun replace(readRevealed: () -> List<DaySearch.Hit<T>>): Boolean = publish { NotebookFields(readRevealed()) }

    private fun publish(readRevealed: () -> NotebookFields<T>): Boolean {
        if (!anyYear) return false
        val page = visit
        val frame = page?.frames?.value
        fun current() = anyYear && visit === page && page?.frames?.value === frame && readable()
        var fields: NotebookFields<T>? = null
        val installed = search.replace {
            grant = null
            revealedFrame = null
            show(emptyList())
            if (current()) fields = readRevealed()
            fields?.takeIf { current() && it.current() }?.hits.orEmpty()
        }
        val next = fields ?: return false
        if (!installed || !current() || !next.current()) return false
        grant = next.current
        revealedFrame = frame
        refresh()
        return true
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
