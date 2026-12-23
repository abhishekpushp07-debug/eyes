package studio.surfaces.clock

internal class ClockSurface<R : Any>(
    private val model: ClockModel<R>,
) {
    var start: R? = null
        private set

    fun begin(row: R): Boolean = model.select(row) { start = it }

    fun finish(
        row: R,
        submit: (LongRange) -> Unit,
    ): Boolean {
        val selected = model.interval(start ?: return false, row) ?: return false
        start = null
        submit(selected)
        return true
    }

    fun tap(
        row: R,
        submit: (LongRange) -> Unit,
    ): Boolean = if (start == null) begin(row) else finish(row, submit)
}
