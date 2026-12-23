package studio.testkit

import studio.kernel.Rng
import kotlin.coroutines.cancellation.CancellationException

public object Props {
    private const val DEFAULT_SEED = 1L
    private const val DEFAULT_RUNS = 200
    private const val MIN_RUNS = 1

    /** Each zero-based run gets an independent stream. Its state replays that case directly. */
    public fun forAll(
        seed: Long = DEFAULT_SEED,
        runs: Int = DEFAULT_RUNS,
        body: (Rng) -> Unit,
    ) {
        require(runs >= MIN_RUNS) { "A property needs at least one run" }
        val root = Rng(seed)
        repeat(runs) { index ->
            val rng = root.fork(index.toString())
            try {
                body(rng)
            } catch (cause: Throwable) {
                if (cause !is AssertionError && cause !is Exception) throw cause
                if (cause is CancellationException || cause is InterruptedException) throw cause
                throw AssertionError(
                    "Property failed at run $index (zero-based), seed $seed. " +
                        "Replay this case with Rng(${rng.state}L). ${cause.message.orEmpty()}",
                    cause,
                )
            }
        }
    }
}
