package studio.engine.query

data class StuckFacts(
    val waitingMs: Long,
    val misses: Int,
    val appsOpened: Int,
    val emptySearches: Int,
    val hintSteps: Int
) {
    init {
        require(waitingMs >= 0 && misses >= 0 && appsOpened >= 0 && emptySearches >= 0 && hintSteps >= 0)
    }
}

data class SignalThresholds(val first: Int, val second: Int, val third: Int) {
    init { require(first > 0 && first <= second && second <= third) }

    fun level(count: Int): Int = when {
        count >= third -> 3
        count >= second -> 2
        count >= first -> 1
        else -> 0
    }
}

/** Auxiliary signals have no default thresholds in P40.07. Only the profile can supply them. */
data class GuidanceTable(
    val missLimit: Int,
    val firstMs: Long = 25_000,
    val secondMs: Long = 60_000,
    val thirdMs: Long = 120_000,
    val apps: SignalThresholds? = null,
    val emptySearches: SignalThresholds? = null,
    val hintSteps: SignalThresholds? = null
) {
    init { require(missLimit > 0 && firstMs > 0 && firstMs <= secondMs && secondMs <= thirdMs) }
}

fun stuckLevel(facts: StuckFacts, table: GuidanceTable): Int {
    val base = when {
        facts.waitingMs >= table.thirdMs || facts.misses >= table.missLimit -> 3
        facts.waitingMs >= table.secondMs || facts.misses >= 2 -> 2
        facts.waitingMs >= table.firstMs || facts.misses >= 1 -> 1
        else -> 0
    }
    return maxOf(
        base,
        table.apps?.level(facts.appsOpened) ?: 0,
        table.emptySearches?.level(facts.emptySearches) ?: 0,
        table.hintSteps?.level(facts.hintSteps) ?: 0
    )
}

data class WaitSpan(val directorMs: Long, val foreground: Boolean) {
    init { require(directorMs >= 0) }
}

/** Start at the saved director wait and add only later spans for the same open question. */
fun stuckForQuestion(
    open: Boolean,
    spans: Iterable<WaitSpan>,
    counts: StuckFacts,
    table: GuidanceTable
): Int {
    if (!open) return 0
    // No longer wait can raise the level. Cap before adding so a long span cannot wrap.
    var elapsed = minOf(counts.waitingMs, table.thirdMs)
    for (span in spans) {
        if (span.foreground) elapsed += minOf(span.directorMs, table.thirdMs - elapsed)
    }
    return stuckLevel(counts.copy(waitingMs = elapsed), table)
}
