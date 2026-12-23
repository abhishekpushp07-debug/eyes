package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.actTargets
import studio.kernel.PinId
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class ResolveActTest {
    private val pack = sample(referenceId).second
    private val index = pack.interactions.indexOfFirst { it.present == Presentation.ACTION }
    private val step = episodeOneAt { index in it.world.pending.optional }
    private val target =
        pack.interactions[index]
            .options
            .first()
            .targets
            .filterIsInstance<Target.Thread>()
            .single()
    private val offer = PinId("P03")

    @Test
    fun openingTheOldChatMakesItsPinAvailableOnce() {
        assertEquals(Block.NeedsSend, step.block)
        assertFalse(offer in step.world.pending.offers)
        assertTrue(target in step.world.actTargets(pack))
        val input = Input.Act(target)
        val opened = validStep(pack, step.world, input)
        assertEquals(step.block, opened.block)
        assertTrue(Emit.PinOffered(offer) in opened.emits)
        assertTrue(offer in opened.world.pending.offers)
        assertFalse(target in opened.world.actTargets(pack))
        val journal = Journal().append(input, step.world, opened)
        assertEquals(listOf<Input>(input), journal.inputs.toList())
        val ignored = validStep(pack, opened.world, input)
        assertSame(opened.world, ignored.world)
        assertTrue(ignored.emits.isEmpty())
        assertSame(journal, journal.append(input, opened.world, ignored))
        val accepted = validStep(pack, opened.world, Input.PinIt(offer))
        assertTrue(offer in accepted.world.inventory)
    }

    @Test
    fun decliningOrLeavingDoesNotOfferThePin() {
        val leave = Input.Choose(index, pack.interactions[index].options.lastIndex)
        val declined = validStep(pack, step.world, leave)
        assertFalse(offer in declined.world.pending.offers)
        val passed = validStep(pack, step.world, Input.Send)
        assertFalse(index in passed.world.pending.optional)
        assertFalse(offer in passed.world.pending.offers)
        assertSame(passed.world, validStep(pack, passed.world, Input.Act(target)).world)
    }
}
