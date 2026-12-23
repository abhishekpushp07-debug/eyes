package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.CardId
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class OpsDeliverTest {
    private val sample = sample()
    private val start = World.start(sample.first, sample.second)
    private val contact = start.cast.contacts.first { it.id != start.player }
    private val thread = start.cast.threads.first { contact.id in it.members }
    private val enter = Op.Enter(OpContext.InThread(thread.id))
    private val time = StoryInstant(MINUTE)

    @Test
    fun membershipAndPresenceUseAliasesAndKeepTheEvent() {
        val who = mapOf("who" to contact.name)
        val ops =
            listOf(
                enter,
                Op.Sys(SysEvent("group.created", who + ("members" to contact.id.value))),
                Op.Sys(SysEvent("presence.online", who)),
                Op.Sys(SysEvent("presence.seen", who), time),
                Op.Sys(SysEvent("group.removed", mapOf("target" to contact.id.value))),
            )
        val state = run(ops).threads.getValue(thread.id)
        assertFalse(contact.id in state.members)
        assertFalse(contact.id in state.online)
        assertEquals(time, state.lastSeen[contact.id])
        assertEquals("group.removed", assertIs<Item.Pill>(state.items.last()).event.kind)
        val joined = run(ops + Op.Sys(SysEvent("group.joined", who)))
        assertTrue(contact.id in joined.threads.getValue(thread.id).members)
    }

    @Test
    fun repeatedCardAndSceneUseOneSequence() {
        val fields = mapOf("series" to "rules", "n" to "1", "text" to "Example")
        val card = Op.Sys(SysEvent("card", fields))
        val place = PlaceId("porch")
        val scene = Op.Scene(place, listOf("At the door"), time)
        val state = run(listOf(enter, Op.Say(contact.id, Body.Text("Hello")), card, card, scene))
        assertEquals(CardId("rules"), state.cards.single().series)
        val items = state.threads.getValue(thread.id).items
        assertEquals("Example", items.filterIsInstance<Item.CardEarned>().single().text)
        assertEquals(place, state.scene)
        val narration = state.timelines.getValue(OpContext.InScene)
        assertIs<Item.SceneHeader>(narration.first())
        assertEquals(time, assertIs<Item.Narration>(narration.last()).at)
    }

    private fun run(ops: List<Op>): World {
        val pack = EpisodePack(sample.second.header, ops + Op.Lock("End", true))
        val step = Vm.run(pack, start)
        assertEquals(Block.Ended, step.block)
        val items = step.emits.filterIsInstance<Emit.ItemAdded>()
        assertEquals(items.indices.map(Int::inc), items.map { it.item.seq })
        return step.world
    }

    private companion object {
        const val MINUTE = 17L
    }
}
