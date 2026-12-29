package studio.sim

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.Presentation
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal object LocalSimulation {
    val mini by lazy { load("mini") }
    val three by lazy { load("three") }
    val field by lazy { load("p65") }
    val calls by lazy { load("p64") }
    val reference by lazy {
        load(
            Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first(),
        )
    }

    fun load(id: String): CompiledInputs =
        checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles").resolve(id)).getOrNull())
}

internal class VmSimulationTest {
    @Test
    fun firstRightReplaysTheSameWorldAndOpeningOps() {
        val pack = LocalSimulation.mini.episodes.first()
        val start = World.start(LocalSimulation.mini.title, pack)
        val trace = Bot.play(pack, start, FirstRight(), Rng(SEED))
        assertEquals(Stop.ENDED, trace.stop)
        val replay =
            assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, Journal(trace.journal.toPersistentList())))
        assertEquals(WorldHash.of(trace.world), WorldHash.of(replay.step.world))
        assertTrue(Vm.run(pack, start).visited.all { trace.ops[it] })
    }

    @Test
    fun allProposedInputsAreAcceptedDuringTwoHundredMiniWalks() {
        val inputs = LocalSimulation.mini
        val pack = inputs.episodes.first()
        val initial = World.start(inputs.title, pack)
        repeat(MINI_RUNS) { run ->
            val random = Rng(run.toLong())
            val driver =
                VmRun(pack, inputs.title.manifest.vocab) { step ->
                    val moves = VmMoves.valid(pack, step, random, inputs.title.manifest.vocab)
                    for (move in moves) {
                        val after = Vm.apply(pack, step.world, move.input).getOrNull()
                        assertTrue(after != null && after.world !== step.world)
                    }
                }
            assertEquals(Stop.ENDED, driver.play(initial, Random(), random).stop)
        }
    }

    @Test
    fun firstProofHasOneMoveForEveryPinAndAnExit() {
        val inputs = LocalSimulation.reference
        val pack = inputs.episodes.first()
        var found = false
        val play =
            VmRun(pack) { step ->
                val index = (step.block as? Block.NeedsChoice)?.interaction
                if (!found && index != null && pack.interactions[index].present == Presentation.PROOF) {
                    val moves = VmMoves.valid(pack, step, Rng(SEED))
                    val proof =
                        moves.map { it.input }.filterIsInstance<Input.Present>().filter {
                            it.interaction ==
                                index
                        }
                    assertEquals(step.world.inventory.pins.keys, proof.map { it.pin }.toSet())
                    assertTrue(moves.any { it.input == Input.Dismiss(index) })
                    found = true
                }
            }
        val trace = play.play(World.start(inputs.title, pack), FirstRight(), Rng(SEED))
        assertTrue(found)
        assertEquals(Stop.ENDED, trace.stop)
    }

    @Test
    fun miniCampaignIsIndependentOfScheduling() {
        val data = LocalSimulation.mini

        fun campaign(threads: Int) =
            Playtest(data.title, LocalPacks.mini, emptyList()).run(CAMPAIGN_RUNS, SEED, threads)
        val serial = campaign(ONE)
        assertEquals(serial, campaign(ONE))
        assertEquals(serial, campaign(FOUR))
        assertTrue(serial.report.failures.isEmpty())
        assertEquals(ZERO, serial.failures.invariants)
        assertTrue(serial.report.stops.all { it[Stop.ENDED] == CAMPAIGN_RUNS })
        System.out.appendLine("Mini first season carries ${serial.episodes.first().carries.distinct}")
    }

    private companion object {
        const val MINI_RUNS = 200
        const val CAMPAIGN_RUNS = 400
        const val ZERO = 0
        const val ONE = 1
        const val FOUR = 4
        const val SEED = 1L
    }
}
