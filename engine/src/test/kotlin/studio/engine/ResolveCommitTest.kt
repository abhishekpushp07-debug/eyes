package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.AttemptState
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.ProblemCode
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal fun EpisodePack.untilChoice(
    start: World,
    index: Int,
): Step {
    var step = CheckedVm.run(this, start)
    repeat(INPUT_LIMIT) {
        if (step.block == Block.NeedsChoice(index)) return step
        val pin =
            step.world.pending.offers.keys
                .firstOrNull()
        val input = pin?.let { Input.PinIt(it) } ?: checkNotNull(firstRightInput(this, step.block))
        step = validStep(this, step.world, input)
    }
    error("Choice was not reached")
}

internal class ResolveCommitTest {
    @Test
    fun firstAnswerControlsTheFollowingBranchAndCannotChange() {
        val (title, pack) = sample(referenceId)
        val flag = FlagId("ASKED")
        val index = pack.interactions.indexOfFirst { def -> def.options.any { flag in it.flags } }
        val opened = pack.untilChoice(World.start(title, pack), index)
        val inside =
            opened.world.cursor.pc
                .inc()
                .inc()
        assertTrue(pack.ops[inside] is Op.Ask)
        val options = pack.interactions[index].options
        assertEquals(TWO, options.size)
        for (pick in options.indices) {
            val input = Input.Choose(index, pick)
            val step = validStep(pack, opened.world, input)
            val record = step.world.pending.attempt(index)
            assertEquals(AttemptState.RESOLVED, record.state)
            assertEquals(pick, record.settled)
            assertEquals(pick == options.indices.first, flag in step.world.flags)
            assertEquals(flag in step.world.flags, inside in step.visited)
            val error = CheckedVm.apply(pack, step.world, input).problemsOrEmpty().single()
            assertEquals(ProblemCode.ENGINE_INPUT_INVALID, error.code)
        }
    }

    private companion object {
        const val TWO = 2
    }
}
