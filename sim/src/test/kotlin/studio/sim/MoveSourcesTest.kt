package studio.sim

import org.junit.Test
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.Presentation
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class MoveSourcesTest {
    private val data = LocalSimulation.mini
    private val pack = data.episodes.first()
    private val start = World.start(data.title, pack)
    private val silent = MoveSource { _, _, _ -> emptyList() }

    /** A second miss is a move the robot does not know. No episode has a question of the other number. */
    private val tooled = pack.interactions.indexOfFirst { it.present == Presentation.TOOL }
    private val good = Move<Input>(Input.Submit(tooled, ThreadId("elsewhere"), FIRST), MoveKind.TARGET)
    private val refused = Move<Input>(Input.Choose(UNKNOWN, FIRST), MoveKind.CHOOSE)
    private val offered = listOf(good, refused)
    private val tool =
        MoveSource { _, step, _ ->
            if (step.block ==
                Block.NeedsChoice(tooled)
            ) {
                offered
            } else {
                emptyList()
            }
        }

    @Test
    fun aSourceWithNothingToOfferLeavesEveryRandomWalkAsItWas() {
        repeat(WALKS) { run ->
            val rng = Rng(run.toLong())
            val without = walk(emptyList()).play(start, Random(), rng)
            val with = walk(listOf(silent, silent)).play(start, Random(), rng)
            assertEquals(without.journal, with.journal)
            assertEquals(WorldHash.of(without.world), WorldHash.of(with.world))
        }
    }

    @Test
    fun offeredMovesFollowTheBuiltInOnesAndRepeatNone() {
        val step = Vm.run(pack, start)
        val known = VmMoves.valid(pack, step, Rng(SEED), sources = emptyList())
        val source = MoveSource { _, _, _ -> listOf(good, known.first(), good) }
        assertEquals(known + good, VmMoves.valid(pack, step, Rng(SEED), sources = listOf(source)))
    }

    @Test
    fun aGoodMoveIsPlayedAndARefusedOneEndsTheRunAsAFault() {
        val policy =
            Policy<Input> { moves, history, rng ->
                moves.firstOrNull { it in offered && it.input !in history }
                    ?: FirstRight<Input>().choose(moves, history, rng)
            }
        val trace = walk(listOf(tool)).play(start, policy, Rng(SEED))
        assertEquals(Stop.FAULTED, trace.stop)
        assertEquals(good.input, trace.journal.last())
        assertTrue(refused.input !in trace.journal)
    }

    @Test
    fun theCampaignCountsARefusedMoveAmongItsFailures() {
        val campaign =
            Campaign<World, Input>(ONE) { _, _, previous, policy, rng ->
                walk(listOf(tool)).play(World.start(data.title, pack, previous.carry()), policy, rng)
            }
        val report = campaign.run(RUNS, SEED, threads = ONE).report
        val faults = report.stops.single().getValue(Stop.FAULTED)
        assertTrue(faults > FIRST)
        assertEquals(faults, report.failures.count { it.stop == Stop.FAULTED })
    }

    private fun walk(sources: List<MoveSource>) = VmRun(pack, data.title.manifest.vocab, sources)

    private fun World?.carry() = this?.result?.carry ?: Carry()

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val UNKNOWN = 9_999
        const val WALKS = 200
        const val RUNS = 200
        const val SEED = 1L
    }
}
