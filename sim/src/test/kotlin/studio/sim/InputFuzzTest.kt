package studio.sim

import org.junit.Test
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.Rng
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

internal class InputFuzzTest {
    @Test
    fun malformedCommandsLeaveTheRunAndJournalIntact() {
        val data = LocalSimulation.mini
        val pack = data.episodes.first()
        val initial = World.start(data.title, pack)
        var rejected = ZERO
        repeat(RUNS) { seed ->
            val rng = Rng(seed.toLong())
            val clean = VmRun(pack, data.title.manifest.vocab).play(initial, Random(), rng)
            assertEquals(Stop.ENDED, clean.stop)
            val steps = clean.journal.indices
            val bursts = steps.burstCounts(rng.fork("invalid"))
            var next = Vm.run(pack, initial)
            var journal = Journal()
            var quiet = Journal()

            fun submit(input: Input) =
                Vm.apply(pack, next.world, input).also { result ->
                    result.getOrNull()?.let { after ->
                        journal = journal.append(input, next.world, after)
                        next = after
                    }
                }
            clean.journal.forEachIndexed { index, accepted ->
                val block = next.block
                val wrong = invalid(block)
                repeat(bursts[index]) { offset ->
                    val input = wrong[offset % wrong.size]
                    val before = next.world
                    val length = journal.inputs.size
                    val result = submit(input)
                    val error = assertIs<Outcome.Err>(result, "seed=$seed step=$index input=$input")
                    assertEquals(ProblemCode.ENGINE_INPUT_INVALID, error.problemsOrEmpty().single().code)
                    assertSame(before, next.world)
                    assertEquals(length, journal.inputs.size)
                    rejected++
                }
                val before = next.world
                val after = assertIs<Outcome.Ok<Step>>(submit(accepted)).value
                quiet = quiet.append(accepted, before, after)
            }
            assertEquals(Block.Ended, next.block)
            assertEquals(quiet, journal)
            assertEquals(WorldHash.of(clean.world), WorldHash.of(next.world))
        }
        assertEquals(RUNS * PER_RUN, rejected)
    }

    private fun IntRange.burstCounts(rng: Rng): IntArray {
        val counts = IntArray(count())
        var state = rng
        repeat(PER_RUN / BURST) {
            val (index, remaining) = state.nextInt(counts.size)
            counts[index] += BURST
            state = remaining
        }
        return counts
    }

    private fun invalid(block: Block): List<Input> =
        buildList {
            val open = (block as? Block.NeedsChoice)?.interaction ?: CLOSED
            add(Input.Choose(open, Int.MAX_VALUE))
            add(Input.Choose(CLOSED, ZERO))
            add(Input.Present(open, PinId("P999999")))
            add(Input.Submit(open, Int.MAX_VALUE))
            add(Input.Fill((block as? Block.NeedsPage)?.page ?: CLOSED, emptyList()))
            add(Input.Timeout(Int.MAX_VALUE))
            if (block != Block.NeedsSend) repeat(SEND_FLOOD) { add(Input.Send) }
        }

    private companion object {
        const val ZERO = 0
        const val CLOSED = -1
        const val RUNS = 200
        const val PER_RUN = 100
        const val BURST = 10
        const val SEND_FLOOD = 4
    }
}
