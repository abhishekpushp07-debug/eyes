package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class VmRunTest {
    @Test
    fun firstPlayerLineWaitsAfterSixDecisions() {
        val (title, pack) = sample()
        var step = CheckedVm.run(pack, World.start(title, pack))
        repeat(CHOICES) {
            val index = assertIs<Block.NeedsChoice>(step.block).interaction
            val option = pack.interactions[index].options.indexOfFirst { it.result == ChoiceResult.RIGHT }
            step = assertNotNull(CheckedVm.apply(pack, step.world, Input.Choose(index, option)).getOrNull())
        }
        assertEquals(Block.NeedsSend, step.block)
        assertEquals(ITEMS + ACTIONS, step.world.seq)
        assertEquals(FIRST_SEND, step.world.cursor.pc)
        assertTrue(FIRST_SEND !in step.visited)
        val again = CheckedVm.run(pack, step.world)
        assertEquals(step.world, again.world)
        assertTrue(again.emits.isEmpty())
    }

    @Test
    fun selfJumpIsContained() {
        val (title, pack) = sample()
        val looping = EpisodePack(pack.header, listOf(Op.Jump(pack.ops.indices.first)))
        val start = World.start(title, looping)
        val step = CheckedVm.run(looping, start)
        assertEquals(Block.Faulted, step.block)
        assertEquals(ProblemCode.ENGINE_RUNAWAY, assertIs<Emit.Faulted>(step.emits.single()).problem.code)
        assertSame(start, step.lastGood)
    }

    private companion object {
        // Both archive bubbles are already visible and consume no live operation or sequence.
        const val ITEMS = 44
        const val ACTIONS = 5
        const val CHOICES = 6
        const val FIRST_SEND = 46
    }
}
