package studio.engine

import studio.engine.vm.Execution
import studio.engine.vm.Input
import studio.engine.vm.ask
import studio.engine.world.AttemptState
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class PendingTest {
    private val fixture = sample()
    private val options = listOf(OptionDef("Again", result = ChoiceResult.WRONG), OptionDef("Finish"))
    private val choice = InteractionDef(Presentation.CARD, null, Resolution.RETRY, "Test", null, options)
    private val pack =
        EpisodePack(
            fixture.second.header,
            listOf(Op.Ask(EXTRA), Op.Ask(FIRST), Op.Ask(FIRST), Op.Lock("End", true)),
            listOf(choice, InteractionDef(Presentation.CARD, null, Resolution.OPTIONAL, "Extra", null, options)),
        )
    private val start = World.start(fixture.first, pack)

    @Test
    fun triesAreRetainedAndSettledQuestionsStayClosed() {
        val opened = CheckedVm.run(pack, start).world
        assertEquals(setOf(EXTRA), opened.pending.optional)
        assertEquals(
            AttemptState.OPEN,
            opened.pending.attempts
                .getValue(FIRST)
                .state,
        )
        val tried = validStep(pack, opened, Input.Choose(FIRST, FIRST)).world
        assertEquals(setOf(FIRST), tried.pending.attempt(FIRST).tried)
        assertEquals(AttemptState.OPEN, tried.pending.attempt(FIRST).state)
        val ended = validStep(pack, tried, Input.Choose(FIRST, EXTRA)).world
        val result = ended.pending.attempt(FIRST)
        assertEquals(AttemptState.RESOLVED, result.state)
        assertEquals(options.size, result.tries)
        assertEquals(EXTRA, result.settled)
        assertEquals(AttemptState.EXPIRED, ended.pending.attempt(EXTRA).state)
        assertNull(ended.pending.interaction)
        assertEquals(FIRST, opened.pending.attempt(FIRST).tries)
    }

    @Test
    fun secondBlockFailsWithoutReplacingFirst() {
        val program = EpisodePack(pack.header, pack.ops, listOf(choice, choice))
        val vm = Execution(program, start)
        vm.ask(Op.Ask(FIRST))
        vm.ask(Op.Ask(EXTRA))
        assertEquals(ProblemCode.ENGINE_INVARIANT, vm.world.fault?.code)
        assertEquals(FIRST, vm.world.pending.interaction)
    }

    private companion object {
        const val FIRST = 0
        const val EXTRA = 1
    }
}
