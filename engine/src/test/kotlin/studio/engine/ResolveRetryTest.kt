package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.AttemptState
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Op
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class ResolveRetryTest {
    @Test
    fun allOrdersOfThreeCorrectionsRemainPlayable() {
        val (title, pack) = sample(referenceId, THIRD)
        val index = pack.interactions.indexOfFirst { it.resolve == Resolution.RETRY }
        val opened = pack.untilChoice(World.start(title, pack), index)
        val options = pack.interactions[index].options
        val wrong = options.indices.filter { options[it].result == ChoiceResult.WRONG }
        val right = options.indexOfFirst { it.result == ChoiceResult.RIGHT }
        assertEquals(THIRD, wrong.size)
        val penalty = options[wrong.first()].flags.single()
        for (first in wrong) {
            for (second in wrong - first) {
                val order = listOf(first, second) + (wrong - first - second)
                var step = opened
                for ((turn, pick) in order.withIndex()) {
                    val input = Input.Choose(index, pick)
                    step = validStep(pack, step.world, input)
                    assertEquals(Block.NeedsChoice(index), step.block)
                    assertTrue(penalty in step.world.flags)
                    assertEquals(turn == FIRST, Emit.FlagSet(penalty) in step.emits)
                    assertTrue(step.emits.none { it is Emit.Closed })
                    assertCorrection(options[pick].outcome, step.emits)
                    val rejected = CheckedVm.apply(pack, step.world, input).problemsOrEmpty().single()
                    assertEquals(ProblemCode.ENGINE_INPUT_INVALID, rejected.code)
                }
                val won = validStep(pack, step.world, Input.Choose(index, right))
                assertEquals(
                    AttemptState.RESOLVED,
                    won.world.pending
                        .attempt(index)
                        .state,
                )
                assertEquals(
                    right,
                    won.world.pending
                        .attempt(index)
                        .settled,
                )
            }
        }
    }

    private fun assertCorrection(
        outcome: List<Op>,
        events: List<Emit>,
    ) {
        val reply = outcome.filterIsInstance<Op.Say>().single()
        val bubble =
            events
                .filterIsInstance<Emit.ItemAdded>()
                .map { it.item }
                .filterIsInstance<Item.Bubble>()
                .single()
        assertEquals(reply.from, bubble.from)
        assertEquals(reply.body, bubble.body)
    }

    private companion object {
        const val FIRST = 0
        const val THIRD = 3
    }
}
