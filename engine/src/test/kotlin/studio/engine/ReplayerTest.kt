package studio.engine

import kotlinx.collections.immutable.toPersistentList
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.testkit.Bench
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class ReplayerTest {
    @Test
    fun reproducesTwoHundredLiveJournalsAtTheReplayBudget() {
        val (title, pack) = sample()
        val runs =
            List(RUNS) { index ->
                val start = World.start(title, pack, seed = index.toLong())
                var last = start
                val journal = Journal(randomPlay(pack, start, index.toLong()) { last = it.world }.toPersistentList())
                val replay = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, journal))
                assertEquals(last, replay.step.world)
                start to journal
            }
        val inputCount = runs.sumOf { (_, journal) -> journal.inputs.size }
        val time =
            Bench.medianMs {
                for ((start, journal) in runs) check(Replayer.replay(pack, start, journal) is ReplayResult.Finished)
            }
        val throughput = inputCount * MILLIS_PER_SECOND / time
        System.out.appendLine("Replay: $RUNS journals, $inputCount inputs, $throughput inputs/s")
        assertTrue(throughput >= MIN_INPUTS_PER_SECOND, "Measured $throughput inputs/s")
    }

    @Test
    fun rejectsTheThirdInputAndReturnsTheStateBeforeIt() {
        val (title, pack) = sample()
        val start = World.start(title, pack)
        val inputs = randomPlay(pack, start, SEED)
        val before =
            inputs
                .take(
                    CORRUPTED_INDEX,
                ).fold(Vm.run(pack, start)) { step, input -> validStep(pack, step.world, input) }
        val invalid = Input.Choose(Int.MAX_VALUE, Int.MAX_VALUE)
        val journal =
            Journal(
                inputs
                    .mapIndexed { position, input ->
                        if (position ==
                            CORRUPTED_INDEX
                        ) {
                            invalid
                        } else {
                            input
                        }
                    }.toPersistentList(),
            )
        val replay = assertIs<ReplayResult.Rejected>(Replayer.replay(pack, start, journal))
        assertEquals(CORRUPTED_INDEX, replay.index)
        assertEquals(before.world, replay.step.world)
        assertEquals(ProblemCode.ENGINE_INPUT_INVALID, replay.problems.single().code)
    }

    private companion object {
        const val RUNS = 200
        const val SEED = 12L
        const val CORRUPTED_INDEX = 2
        const val MILLIS_PER_SECOND = 1_000.0
        const val MIN_INPUTS_PER_SECOND = 20_000.0
    }
}
