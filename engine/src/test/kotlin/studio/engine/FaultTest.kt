package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.FlagExpr
import studio.kernel.Rng
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame

internal class FaultTest {
    @Test
    fun invalidInstructionIndexesProduceOnlyFaultSteps() {
        val (title, sample) = sample()
        val condition = assertNotNull(FlagExpr.parse("ABSENT").getOrNull())
        var rng = Rng(SEED)
        repeat(CASES) { index ->
            val (draw, next) = rng.nextInt(INDEX_RANGE)
            rng = next
            val absent = draw + FIRST_INVALID
            val malformed =
                when (index % OPERAND_KINDS) {
                    ASK -> Op.Ask(absent)
                    PAGE -> Op.Page(absent)
                    JUMP -> Op.Jump(absent)
                    else -> Op.JumpUnless(condition, absent)
                }
            val pack = EpisodePack(sample.header, listOf(Op.Enter(OpContext.InScene), malformed, Op.Lock("End", true)))
            val start = World.start(title, pack)
            val step = Vm.run(pack, start)
            assertEquals(Block.Faulted, step.block)
            assertEquals(Status.FAULTED, step.world.status)
            assertSame(start, step.lastGood)
            assertEquals(step.world.fault, assertIs<Emit.Faulted>(step.emits.last()).problem)
        }
        System.out.appendLine("Fault injection: $CASES invalid operands stopped cleanly")
    }

    @Test
    fun retainsTheCheckpointFromBeforeTheFaultingSend() {
        val (title, sample) = sample()
        val player = World.start(title, sample).player
        val pack =
            EpisodePack(
                sample.header,
                listOf(
                    Op.Enter(OpContext.InScene),
                    Op.Say(player, Body.Text("Send")),
                    Op.Ask(FIRST_INVALID),
                    Op.Lock("End", true),
                ),
            )
        val waiting = Vm.run(pack, World.start(title, pack))
        assertEquals(Block.NeedsSend, waiting.block)
        val failure = assertNotNull(Vm.apply(pack, waiting.world, Input.Send).getOrNull())
        assertEquals(Block.Faulted, failure.block)
        assertSame(waiting.world, failure.lastGood)
        assertEquals(FAULTING_ASK, assertNotNull(failure.world.fault).opIndex)
    }

    private companion object {
        const val CASES = 300
        const val SEED = 19L
        const val INDEX_RANGE = 500
        const val FIRST_INVALID = 4
        const val OPERAND_KINDS = 4
        const val ASK = 0
        const val PAGE = 1
        const val JUMP = 2
        const val FAULTING_ASK = 2
    }
}
