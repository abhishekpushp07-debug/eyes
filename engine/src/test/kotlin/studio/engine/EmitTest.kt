package studio.engine

import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Execution
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.FlagId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

internal class EmitTest {
    @Test
    fun reportsStateChangesBeforeTheTwoMessages() {
        val (title, pack) = sample()
        val start = World.start(title, pack)
        val interaction = pack.interactions.indices.first
        val waiting = start.copy(pending = start.pending.copy(interaction = interaction))
        val execution = Execution(pack, waiting)
        val flag = FlagId("READ")
        val lines = listOf("First", "Second").map { Op.Say(start.player, Body.Text(it)) }
        val choice = OptionDef("Read", flags = listOf(flag, flag), outcome = lines)
        execution.choose(interaction, choice)
        choice.outcome.forEach { execution.bubble(assertIs<Op.Say>(it)) }
        assertNull(execution.world.pending.interaction)
        val events = execution.emits
        assertEquals(Emit.Closed(interaction, CloseReason.CHOSEN), events.first())
        assertEquals(Emit.FlagSet(flag), events[FLAG_INDEX])
        val bubbles = events.drop(PREAMBLE).map { assertIs<Item.Bubble>(assertIs<Emit.ItemAdded>(it).item) }
        assertEquals(lines.map { it.body }, bubbles.map { it.body })
    }

    private companion object {
        const val PREAMBLE = 2
        const val FLAG_INDEX = 1
    }
}
