package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Invariants
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.FlagId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.MeterChange
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class EmitTest {
    private val fixture = sample()
    private val start = World.start(fixture.first, fixture.second)

    private fun select(option: OptionDef): List<Emit> {
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Read", null, listOf(option))
        val ops = listOf(Op.Ask(FIRST), Op.Say(start.player, Body.Text("Next")), Op.Lock("End", true))
        val pack = EpisodePack(fixture.second.header, ops, listOf(ask))
        val waiting = CheckedVm.run(pack, start)
        assertTrue(Invariants.check(pack, waiting.world).isEmpty())
        val result = CheckedVm.apply(pack, waiting.world, Input.Choose(FIRST, FIRST))
        val step = assertNotNull(result.getOrNull())
        assertTrue(Invariants.check(pack, step.world).isEmpty())
        assertEquals(Block.NeedsSend, step.block)
        assertNull(step.world.pending.interaction)
        return step.emits
    }

    @Test
    fun reportsStateChangesBeforeTheTwoMessages() {
        val flag = FlagId("READ")
        val lines = listOf("First", "Second").map { Op.Say(start.player, Body.Text(it)) }
        val events = select(OptionDef("Read", say = "First", flags = listOf(flag, flag), outcome = lines))
        assertEquals(Emit.Closed(FIRST, CloseReason.CHOSEN), events[FLAG_INDEX])
        assertEquals(Emit.FlagSet(flag), events.first())
        val bubbles = events.drop(PREAMBLE).map { assertIs<Item.Bubble>(assertIs<Emit.ItemAdded>(it).item) }
        assertEquals(lines.map { it.body }, bubbles.map { it.body })
    }

    @Test
    fun saturationEmitsOnlyOneActualMeterChange() {
        val meter =
            fixture.first.manifest.meters
                .first()
        val ceiling = MeterChange(meter.id, Int.MAX_VALUE)
        val events = select(OptionDef("Increase", meters = listOf(ceiling, ceiling)))
        assertEquals(
            Emit.MeterChanged(meter.id, meter.start, meter.max),
            events.filterIsInstance<Emit.MeterChanged>().single(),
        )
    }

    private companion object {
        const val FIRST = 0
        const val PREAMBLE = 2
        const val FLAG_INDEX = 1
    }
}
