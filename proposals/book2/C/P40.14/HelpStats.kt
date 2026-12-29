package studio.engine.query

/** One episode, on the engine writer only. No world dependency or player selector. */
internal class HelpStats(val episode: Int) {
    enum class Kind { Written, Kind, Place, Options }
    data class Visit(val interaction: Int, val occurrence: Long)
    data class Question(
        val misses: Int, val steps: List<Kind>, val optionsUsed: Boolean, val coachShown: Boolean, val elapsedMs: Long
    )
    data class Totals(
        val misses: Long, val steps: Map<Kind, Int>, val options: Int, val coaches: Int, val elapsedMs: Long
    )

    private val completed = linkedMapOf<Visit, Question>()
    private var active: Visit? = null
    private var start = 0L
    private val steps = mutableListOf<Kind>()

    fun open(visit: Visit, directorMs: Long): Boolean {
        if (active != null || visit in completed || directorMs < 0) return false
        active = visit
        start = directorMs
        steps.clear()
        return true
    }

    /** Only after eligibility and kind checks by the writer. A retry cannot consume another ordinal. */
    fun accept(visit: Visit, ordinal: Int, kind: Kind): Boolean {
        if (visit != active || ordinal != steps.size || steps.lastOrNull() == Kind.Options) return false
        steps.add(kind)
        return true
    }

    fun answer(visit: Visit, directorMs: Long, misses: Int, optionsUsed: Boolean, coachShown: Boolean): Boolean {
        if (visit != active || directorMs < start || misses < 0) return false
        completed[visit] = Question(misses, steps.toList(), optionsUsed, coachShown, directorMs - start)
        active = null
        return true
    }

    fun questions(): Map<Visit, Question> = completed.mapValues { (_, q) -> q.copy(steps = q.steps.toList()) }

    fun totals(): Totals {
        val rows = completed.values
        return Totals(
            rows.sumOf { it.misses.toLong() },
            rows.asSequence().flatMap { it.steps }.groupingBy { it }.eachCount(),
            rows.count { it.optionsUsed },
            rows.count { it.coachShown },
            rows.fold(0L) { sum, q -> Math.addExact(sum, q.elapsedMs) }
        )
    }
}
