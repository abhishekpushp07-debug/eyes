package studio.engine.vm

import org.junit.Assert.*
import org.junit.Test
import studio.engine.world.Pending
import studio.engine.world.World
import studio.script.model.ir.ForeseenIssue
import studio.script.model.ir.ForeseenIssue.Link
import studio.script.model.ir.ForeseenIssue.Pick

internal class ForeseenChoicesTest {
    private val links = listOf(Link(Pick(7, 0), Pick(2, 1)), Link(Pick(2, 1), Pick(4, 0)))
    private val plan = ForeseenPlan(ForeseenIssue("fixture", links))
    private val first = Step(World(Pending(7)), listOf(Emit(9)), Block.NeedsChoice(7))
    private val action = Input.Choose(7, 0)
    private fun apply(w: World, input: Input.Choose): Step? {
        if (input.option !in 0..1 || input.interaction != w.pending.interaction) return null
        val next = when (input.interaction) {
            7 -> 2
            2 -> 4
            else -> null
        }
        val world = World(Pending(next), 10 * w.score + input.option + 1)
        val block = next?.let { Block.NeedsChoice(it) } ?: Block.Ended
        return Step(world, listOf(Emit(input.interaction)), block, listOf(input.interaction + 10))
    }

    private val choices = ForeseenChoices(plan, ::apply)
    private val opened = choices.open(first)

    @Test fun chainIsOnePublicationAndReplayDoesNotApplyTwice() {
        val done = requireNotNull(choices.choose(opened, action))
        assertEquals(Block.Ended, done.step.block)
        assertEquals(121, done.step.world.score)
        assertEquals(listOf(7, 2, 4), done.emitted.map { it.marker })
        assertEquals(listOf(action, Input.Choose(2, 1), Input.Choose(4, 0)), done.journal.inputs)
        val replay = requireNotNull(choices.replay(first, done.journal))
        assertEquals(done.state.journal, replay.state.journal)
        assertEquals(2, replay.state.journal.filterIsInstance<ForeseenPlan.Foreseen>().size)
        assertEquals(done.step.world.score, replay.step.world.score)
        assertEquals(done.emitted, replay.emitted)
        assertEquals(listOf(17, 12, 14), done.visited)
        assertEquals(done.visited, replay.visited)
    }

    @Test fun alternatePickReturnsControlAndReplayResumesAtPrompt() {
        val saved = Journal().append(action.copy(option = 1))
        val frame = requireNotNull(choices.replay(first, saved))
        assertEquals(Block.NeedsChoice(2), frame.step.block)
        assertEquals(listOf(Emit(7)), frame.emitted)
        assertEquals(Block.NeedsChoice(4), choices.choose(frame, Input.Choose(2, 0))?.step?.block)
    }

    @Test fun truncatedChangedOrExtraAutomaticInputFails() {
        val short = Journal().append(action)
        assertNull(choices.replay(first, short))
        assertNull(choices.replay(first, short.append(Input.Choose(2, 0)).append(Input.Choose(4, 0))))
        val done = requireNotNull(choices.choose(opened, action))
        assertNull(choices.replay(first, done.journal.append(action)))
        assertNull(choices.replay(first, Journal().append(Input.Send)))
    }

    @Test fun staleOrInconsistentCursorsNeverDispatch() {
        val guard = ForeseenChoices(plan) { _, _ -> error("unexpected dispatch") }
        assertNull(guard.choose(opened, action.copy(interaction = 1)))
        assertNull(guard.choose(guard.open(first.copy(block = Block.NeedsChoice(1))), Input.Choose(1, 0)))
        assertNull(guard.choose(guard.open(first.copy(block = Block.NeedsSend)), action))
    }

    @Test fun invalidChildDoesNotCommitTheParent() {
        for (bad in listOf<Block?>(null, Block.Faulted, Block.NeedsChoice(2))) {
            val broken = ForeseenChoices(plan) { world, input ->
                if (input == action) apply(world, input) else bad?.let { Step(world, emptyList(), it) }
            }
            assertNull(broken.choose(opened, action))
            assertTrue(opened.journal.inputs.isEmpty())
            assertTrue(opened.state.journal.isEmpty())
        }
    }

    @Test fun cycleStopsEvenIfEveryStepAllocatesANewWorld() {
        var calls = 0
        val loop = ForeseenChoices(plan) { _, _ ->
            calls++
            Step(World(Pending(2)), emptyList(), Block.NeedsChoice(2))
        }
        assertNull(loop.choose(opened, action))
        assertEquals(2, calls)
    }
}
