package studio.surfaces.search

/** One visible panel at a time. Keep the last one-day handles private while the wheels are active. */
internal class SearchTimeFilter<D, R, T : Any>(
    private val state: SearchState<TimeSearch<D>, R>,
    private val dates: DaySearch<T>,
    private var saved: TimeSearch<D>,
) {
    var window: TimeSearch<D>? = saved
        private set

    fun useAnyYear() {
        window = null
        // Blank, non-time-only input retires pending and running queries without losing recent searches.
        state.change("", saved, nowMs = 0L)
    }

    fun selectDate(day: Int, month: Int): List<DaySearch.Group<T>> =
        if (window == null) dates.groups(day, month) else emptyList()

    fun useWindow(nowMs: Long, current: TimeSearch<D> = saved) {
        dates.useWindow()
        saved = current
        window = current
        state.change("", current, nowMs, timeOnly = true)
    }

    /** Supply a fresh revealed day on a slot or branch change, before replacing the visible fields. */
    fun reset(current: TimeSearch<D>) {
        state.clear()
        dates.replace { emptyList() }
        saved = current
        window = current
    }
}
