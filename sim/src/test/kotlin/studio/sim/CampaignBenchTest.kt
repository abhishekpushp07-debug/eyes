package studio.sim

import org.junit.Test
import studio.engine.vm.Input
import studio.engine.vm.Invariants
import studio.engine.world.Carry
import studio.engine.world.World
import java.lang.management.ManagementFactory
import java.util.concurrent.atomic.LongAdder
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

internal class CampaignBenchTest {
    @Test
    fun fullCarriedSeasonFitsTheFourCoreBudget() {
        val data = LocalSimulation.reference
        assertEquals(EPISODES, data.episodes.size)
        val robots = data.episodes.map { VmRun(it, data.title.manifest.vocab) }
        val times = List(EPISODES) { LongAdder() }
        val heap = ManagementFactory.getMemoryMXBean()
        var peak = heap.heapMemoryUsage.used
        val simulation =
            Campaign<World, Input>(
                EPISODES,
                observe = { _, episode, trace ->
                    peak = maxOf(peak, heap.heapMemoryUsage.used)
                    assertTrue(Invariants.check(data.episodes[episode.dec()], trace.world).isEmpty())
                },
            ) { _, episode, previous, policy, rng ->
                val index = episode.dec()
                val start = TimeSource.Monotonic.markNow()
                val pack = data.episodes[index]
                val carry = previous?.takeIf { it.episode.season == pack.header.season }?.result?.carry ?: Carry()
                val world = World.start(data.title, pack, carry)
                robots[index].play(world, policy, rng).also {
                    times[index].add(start.elapsedNow().inWholeNanoseconds)
                }
            }
        val result = simulation.run(RUNS, SEED, threads = THREADS)
        result.report.stops.forEachIndexed { index, stops ->
            assertEquals(mapOf(Stop.ENDED to RUNS), stops)
            val rate = RUNS * NANOS_PER_SECOND / times[index].sum()
            System.out.appendLine("Episode ${index.inc()} runs=$RUNS perWorkerSecond=$rate")
        }
        System.out.appendLine(
            "Season runs=${RUNS * EPISODES} elapsedMs=${result.elapsed.inWholeMilliseconds} sampledPeakBytes=$peak",
        )
        assertTrue(result.elapsed < BUDGET.seconds, "Season took ${result.elapsed}, budget is $BUDGET s")
    }

    private companion object {
        const val RUNS = 4_000
        const val SEED = 1L
        const val EPISODES = 6
        const val THREADS = 4
        const val NANOS_PER_SECOND = 1_000_000_000L
        const val BUDGET = 90
    }
}
