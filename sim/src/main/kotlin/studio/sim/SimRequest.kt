package studio.sim

public data class SimRequest(
    val title: String,
    val runs: Int,
    val seed: Long,
    val episode: Int?,
)

public data class SimulationFailures(
    val invariants: Int = 0,
    val rules: Int = 0,
)

public data class SimSummary(
    val episodes: Int,
    val runs: Int,
    val faults: Int,
    val softLocks: Int,
    val failures: SimulationFailures = SimulationFailures(),
) {
    public fun lines(): List<String> =
        listOf(
            "Episodes $episodes",
            "Runs $runs",
            "Faults $faults",
            "Soft locks $softLocks",
            "Invariant violations ${failures.invariants}",
            "Failed simulation rules ${failures.rules}",
        )

    public val successful: Boolean
        get() = faults == ZERO && softLocks == ZERO && failures.invariants == ZERO && failures.rules == ZERO
}

private const val ZERO = 0
