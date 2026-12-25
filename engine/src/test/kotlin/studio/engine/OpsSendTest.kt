package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SayMeta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class OpsSendTest {
    private val fixture = sample()
    private val start = World.start(fixture.first, fixture.second)
    private val first = Op.Say(start.player, Body.Text("One"))
    private val second = Op.Say(start.player, Body.Text("Two"))
    private val end = Op.Lock("End", true)

    @Test
    fun eachMainMessageNeedsOneTapAndOneVisit() {
        val pack = EpisodePack(fixture.second.header, listOf(first, second, end))
        val step = CheckedVm.run(pack, start)
        assertEquals(Block.NeedsSend, step.block)
        assertTrue(step.visited.isEmpty())
        assertTrue(step.emits.isEmpty())
        val one = assertNotNull(CheckedVm.apply(pack, step.world, Input.Send).getOrNull())
        assertEquals(Block.NeedsSend, one.block)
        assertEquals(listOf(FIRST), one.visited.toList())
        assertEquals(first.body, assertIs<Item.Bubble>(assertIs<Emit.ItemAdded>(one.emits.single()).item).body)
        val two = assertNotNull(CheckedVm.apply(pack, one.world, Input.Send).getOrNull())
        assertEquals(Block.Ended, two.block)
        assertEquals(pack.ops.indices.toList(), one.visited + two.visited)
        assertEquals(second.body, assertIs<Item.Bubble>(assertIs<Emit.ItemAdded>(two.emits.first()).item).body)
    }

    @Test
    fun aDatedPlayerMessageAppearsBeforeTheNextLiveSend() {
        val old = first.copy(at = StoryInstant(MIDNIGHT), meta = SayMeta(dated = true))
        val pack = EpisodePack(fixture.second.header, listOf(old, second, end))
        val step = CheckedVm.run(pack, start)
        val item = assertIs<Item.Bubble>(assertIs<Emit.ItemAdded>(step.emits.single()).item)
        assertEquals(old.body, item.body)
        assertTrue(item.meta.dated)
        assertEquals(listOf(FIRST), step.visited.toList())
        assertEquals(Block.NeedsSend, step.block)
        val sent = assertNotNull(CheckedVm.apply(pack, step.world, Input.Send).getOrNull())
        assertEquals(Block.Ended, sent.block)
        assertEquals(second.body, assertIs<Item.Bubble>(assertIs<Emit.ItemAdded>(sent.emits.first()).item).body)
    }

    @Test
    fun choiceDeliversItsOwnLines() {
        val option = OptionDef("Answer", say = "One", outcome = listOf(first, second))
        val choice = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Pick", null, listOf(option))
        val pack = EpisodePack(fixture.second.header, listOf(Op.Ask(FIRST), end), listOf(choice))
        val ask = CheckedVm.run(pack, start)
        val bad = CheckedVm.apply(pack, ask.world, Input.Send)
        assertEquals(ProblemCode.ENGINE_INPUT_INVALID, bad.problemsOrEmpty().single().code)
        val pick = Input.Choose(FIRST, FIRST)
        val done = assertNotNull(CheckedVm.apply(pack, ask.world, pick).getOrNull())
        assertEquals(Block.Ended, done.block)
        assertEquals(listOf(pack.ops.lastIndex), done.visited.toList())
        val lines = done.emits.filterIsInstance<Emit.ItemAdded>().map { assertIs<Item.Bubble>(it.item).body }
        assertEquals(listOf(first.body, second.body), lines)
    }

    private companion object {
        const val MIDNIGHT = 0L
        const val FIRST = 0
    }
}
