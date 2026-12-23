package studio.testkit

import kotlin.time.DurationUnit
import kotlin.time.measureTime

public object Bench {
    private const val DEFAULT_WARMUP = 3
    private const val DEFAULT_RUNS = 9
    private const val MIN_RUNS = 1
    private const val MIN_WARMUP = 0
    private const val PAIR_SIZE = 2
    private const val ZERO_MS = 0.0

    /** Monotonic elapsed milliseconds include time blocked or asleep. Warmups are discarded. */
    public fun medianMs(
        warmup: Int = DEFAULT_WARMUP,
        runs: Int = DEFAULT_RUNS,
        block: () -> Unit,
    ): Double {
        require(warmup >= MIN_WARMUP) { "Warmup count must be nonnegative" }
        require(runs >= MIN_RUNS) { "At least one timed run is required" }
        repeat(warmup) { block() }
        val samples = DoubleArray(runs) { measureTime(block).toDouble(DurationUnit.MILLISECONDS) }
        return medianInPlace(samples)
    }

    /** Supply twice the expected JVM time as the budget to allow for normal timing variation. */
    public fun assertUnder(
        name: String,
        budgetMs: Number,
        warmup: Int = DEFAULT_WARMUP,
        runs: Int = DEFAULT_RUNS,
        block: () -> Unit,
    ) {
        val limit = budgetMs.toDouble()
        require(limit.isFinite() && limit > ZERO_MS) { "Budget must be finite and positive" }
        val measured = medianMs(warmup, runs, block)
        if (measured >= limit) {
            throw AssertionError("$name median $measured ms exceeds or equals budget $budgetMs ms over $runs runs")
        }
    }

    internal fun medianInPlace(samples: DoubleArray): Double {
        samples.sort()
        val lower = samples.lastIndex / PAIR_SIZE
        val upper = samples.size / PAIR_SIZE
        return (samples[lower] + samples[upper]) / PAIR_SIZE
    }
}
