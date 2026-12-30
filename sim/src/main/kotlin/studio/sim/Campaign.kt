package studio.sim

import studio.kernel.Rng
import java.util.BitSet
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.time.Duration
import kotlin.time.TimeSource

internal data class FailedRun<I : Any>(
    val run: Int,
    val seed: Long,
    val stop: Stop,
    val journals: List<List<I>>,
    val diagnosis: Diagnosis?,
) {
    val episode: Int get() = journals.size
    val journal: List<I> get() = journals.last()
}

internal data class CampaignReport<I : Any>(
    val stops: List<Map<Stop, Int>>,
    val visits: List<Map<OptionKey, Int>>,
    val ops: List<BitSet>,
    val failures: List<FailedRun<I>>,
    val sampledSteps: Int,
) {
    val lost: Int get() = failures.sumOf { it.diagnosis?.lost ?: ZERO }
}

internal class CampaignResult<I : Any>(
    val report: CampaignReport<I>,
    val elapsed: Duration,
)

internal fun interface PolicyMix<I : Any> {
    fun choose(
        draw: Int,
        visits: Map<OptionKey, Int>,
    ): Policy<I>

    companion object {
        fun <I : Any> standard(): PolicyMix<I> =
            PolicyMix { draw, visits ->
                when (draw) {
                    in ZERO..UNIFORM_LAST -> Random()
                    in CAUTIOUS_FIRST..CAUTIOUS_LAST -> Cautious()
                    else -> Weighted(visits)
                }
            }

        /** The same robots, but none knows what others did before it. So the seed of a season is enough to play it again. */
        fun <I : Any> alone(): PolicyMix<I> =
            standard<I>().let { mix -> PolicyMix { draw, _ -> mix.choose(draw, emptyMap()) } }
    }
}

/** Each run is a season. The next episode consumes only the preceding episode's actual final world. */
internal class Campaign<W : Any, I : Any>(
    private val episodes: Int,
    private val observe: (Int, Int, RunTrace<W, I>) -> Unit = { _, _, _ -> },
    private val play: (run: Int, episode: Int, previous: W?, policy: Policy<I>, rng: Rng) -> RunTrace<W, I>,
) {
    init {
        require(episodes > ZERO)
    }

    fun run(
        runs: Int,
        seed: Long,
        policyMix: PolicyMix<I> = PolicyMix.standard(),
        threads: Int = Runtime.getRuntime().availableProcessors(),
        saveFirst: (FailedRun<I>) -> Unit = {},
    ): CampaignResult<I> {
        require(runs > ZERO && threads > ZERO)
        val start = TimeSource.Monotonic.markNow()
        val stats = Stats<I>(episodes)
        val pool = Executors.newFixedThreadPool(minOf(threads, runs, BATCH_SIZE))
        try {
            for (first in ZERO until runs step BATCH_SIZE) {
                val stop = first + minOf(BATCH_SIZE, runs - first)
                val snapshot = stats.visits.map { it.toMap() }
                val jobs =
                    (first until stop).map { run ->
                        Callable { season(run, Rng(seed).fork(run.toString()), snapshot, policyMix) }
                    }
                // invokeAll preserves submission order. Counts change only between fixed batches.
                pool.invokeAll(jobs).forEachIndexed { offset, future ->
                    val run = first + offset
                    val completed = future.get()
                    stats.add(run, Rng(seed).fork(run.toString()).state, completed)
                    completed.forEachIndexed { index, trace -> observe(run, index.inc(), trace) }
                }
            }
        } finally {
            pool.shutdownNow()
        }
        stats.failures.firstOrNull()?.let(saveFirst)
        val report = CampaignReport(stats.stops, stats.visits, stats.ops, stats.failures, stats.sampledSteps)
        return CampaignResult(report, start.elapsedNow())
    }

    /** One season again from the seed a failure names. It is the same one as long as [policyMix] does not read the visits. */
    fun replay(
        seed: Long,
        policyMix: PolicyMix<I>,
    ): List<RunTrace<W, I>> = season(ZERO, Rng(seed), List(episodes) { emptyMap() }, policyMix)

    private fun season(
        run: Int,
        rng: Rng,
        visits: List<Map<OptionKey, Int>>,
        mix: PolicyMix<I>,
    ): List<RunTrace<W, I>> {
        val draw = rng.nextInt(PARTS).first
        var previous: W? = null
        return buildList {
            for (episode in ONE..episodes) {
                val policy = mix.choose(draw, visits[episode - ONE])
                val trace = play(run, episode, previous, policy, rng.fork(episode.toString()))
                add(trace)
                if (trace.stop != Stop.ENDED) break
                previous = trace.world
            }
        }
    }

    private class Stats<I : Any>(
        episodes: Int,
    ) {
        val stops = List(episodes) { mutableMapOf<Stop, Int>() }
        val visits = List(episodes) { mutableMapOf<OptionKey, Int>() }
        val ops = List(episodes) { BitSet() }
        val failures = mutableListOf<FailedRun<I>>()
        var sampledSteps = ZERO

        fun <W : Any> add(
            run: Int,
            seed: Long,
            traces: List<RunTrace<W, I>>,
        ) {
            traces.forEachIndexed { index, trace ->
                stops[index].merge(trace.stop, ONE, Int::plus)
                sampledSteps += trace.evidence?.checked ?: ZERO
                trace.picks.forEach { (key, count) -> visits[index].merge(key, count, Int::plus) }
                ops[index].or(trace.ops)
                if (trace.stop != Stop.ENDED) {
                    failures.add(FailedRun(run, seed, trace.stop, traces.map { it.journal }, trace.evidence?.diagnosis))
                }
            }
        }
    }

    private companion object {
        const val BATCH_SIZE = 32
        const val PARTS = 10
    }
}

private const val CAUTIOUS_FIRST = 7
private const val CAUTIOUS_LAST = 8
private const val ONE = 1
private const val UNIFORM_LAST = 6
private const val ZERO = 0
