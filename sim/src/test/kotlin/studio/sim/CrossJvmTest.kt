package studio.sim

import org.junit.Test
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Hash
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class CrossJvmTest {
    @Test
    fun seasonEndingsInSeedOrderMatchTheCommittedDigest() {
        val data = LocalSimulation.reference
        val episodes = data.episodes
        val endings = mutableListOf<String>()
        val campaign =
            Campaign<World, Input>(
                episodes.size,
                observe = { run, episode, trace ->
                    if (episode == episodes.size) {
                        assertEquals(run, endings.size)
                        endings.add(WorldHash.of(trace.world))
                    }
                },
            ) { _, episode, previous, policy, rng ->
                val pack = episodes[episode.dec()]
                val carry = previous?.result?.carry ?: Carry()
                val start = World.start(data.title, pack, carry)
                // Built-in moves only: the digest stays the engine's when a phase teaches the robot something new.
                VmRun(pack, data.title.manifest.vocab, emptyList()).play(start, policy, rng)
            }
        val report = campaign.run(RUNS, SEED).report
        assertTrue(report.failures.isEmpty())
        assertEquals(RUNS, endings.size)
        // A literal LF between hashes gives the same bytes on every platform.
        val summary = Hash.sha256(endings.joinToString("\n").encodeToByteArray()).hex
        System.out.appendLine("Campaign hash for $RUNS seasons $summary")
        assertEquals(Fixtures.read("sim/expected-hash.txt").trim(), summary)
    }

    private companion object {
        const val RUNS = 400
        const val SEED = 1L
    }
}
