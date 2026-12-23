package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Execution
import studio.engine.vm.Input
import studio.engine.vm.accept
import studio.engine.world.AttemptState
import studio.engine.world.World
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class DismissTest {
    private val fixture = sample(referenceId)
    private val pack = fixture.second
    private val start = World.start(fixture.first, pack)

    @Test
    fun lightsProofAllowsTheSameEvidenceUntilTheNextContext() {
        val lights = pack.interactions.indexOfLast { it.present == Presentation.PROOF }
        val def = pack.interactions[lights]
        val right = def.options.first()
        val open = atProof(pack, start, lights, right.pins)
        val end = assertNotNull(def.closesAt)
        assertIs<Op.Enter>(pack.ops[end])
        val input = Input.Present(lights, right.pins.first())
        // No player send separates this Ask from the next Enter. Inspect the accepted input before run.
        val execution = Execution(pack, open)
        assertNull(execution.accept(Input.Dismiss(lights)))
        val aside = execution.world
        assertNull(aside.pending.interaction)
        assertTrue(aside.cursor.pc < end)
        assertTrue(lights in aside.pending.optional)
        assertEquals(open.pending.attempt(lights).anchor, aside.pending.attempt(lights).anchor)
        val won = validStep(pack, aside, input)
        assertEquals(
            AttemptState.RESOLVED,
            won.world.pending
                .attempt(lights)
                .state,
        )
        assertTrue(won.world.flags.containsAll(right.flags))
        val passed = validStep(pack, open, Input.Dismiss(lights))
        assertTrue(passed.world.cursor.pc >= end)
        assertTrue(Emit.Closed(lights, CloseReason.EXPIRED) in passed.emits)
        assertEquals(
            AttemptState.EXPIRED,
            passed.world.pending
                .attempt(lights)
                .state,
        )
        assertFalse(lights in passed.world.pending.optional)
        rejectProof(pack, passed.world, input)
    }

    @Test
    fun inspectorCanBeAnsweredAtTheFollowingSendWithoutConsumingIt() {
        val index = pack.interactions.indexOfFirst { it.present == Presentation.PROOF }
        var step = CheckedVm.run(pack, start)
        while (step.block != Block.NeedsChoice(index)) {
            step = validStep(pack, step.world, checkNotNull(firstRightInput(pack, step.block)))
        }
        val record = step.world.pending.attempt(index)
        val aside = validStep(pack, step.world, Input.Dismiss(index))
        assertEquals(Block.NeedsSend, aside.block)
        assertEquals(record.copy(dismissed = true), aside.world.pending.attempt(index))
        assertTrue(aside.emits.isEmpty())
        val pin =
            pack.interactions[index]
                .options
                .first()
                .pins
                .first()
        val answer = validStep(pack, aside.world, Input.Present(index, pin))
        assertEquals(
            AttemptState.RESOLVED,
            answer.world.pending
                .attempt(index)
                .state,
        )
        assertEquals(aside.world.cursor, answer.world.cursor)
        assertEquals(Block.NeedsSend, answer.block)
        val passed = validStep(pack, aside.world, Input.Send)
        assertEquals(
            AttemptState.EXPIRED,
            passed.world.pending
                .attempt(index)
                .state,
        )
        rejectProof(pack, passed.world, Input.Present(index, pin))
    }
}
