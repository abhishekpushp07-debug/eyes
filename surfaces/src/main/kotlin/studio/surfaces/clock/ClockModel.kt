package studio.surfaces.clock

/** Input has already been restricted to the artifact's revealed statements. */
internal class ClockModel<R>(
    statements: Map<R, Long>,
) {
    private val rows = statements.toMap()
    val statements: List<R> get() = rows.keys.toList()

    fun select(
        row: R,
        submit: (R) -> Unit,
    ): Boolean {
        if (row !in rows) return false
        submit(row)
        return true
    }

    fun interval(
        first: R,
        second: R,
    ): LongRange? {
        val a = rows[first] ?: return null
        val b = rows[second] ?: return null
        return minOf(a, b)..maxOf(a, b)
    }
}
