package studio.script.compiler.bind

import java.time.YearMonth

/** The report stays in the compiler. Only the query and answer mode travel to the player. */
internal object FoundArtifactBinding {
    data class Query(val day: Int, val month: Int, val deduction: Boolean)
    data class Report<T>(val query: Query?, val items: Map<String, List<T>>, val error: String?)

    private val date = Regex("""date\s*\(\s*([0-9]{1,2})\s*,\s*([0-9]{1,2})\s*\)""")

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
