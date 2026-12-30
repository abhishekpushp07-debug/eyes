package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PinDef
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** What only the moment can say is asked of a hand, and never of a journal. */
@Suppress("MagicNumber")
internal class RefusalTest : UpdateRig() {
    private val ticket = PinDef(PinId("ticket"), "Ticket", "")
    private val right = Input.Submit(0, said("alpha one"))

    private fun refused(
        pack: EpisodePack,
        input: Input,
    ): String {
        val world = Vm.run(pack, World.start(title, pack)).world
        return assertIs<Outcome.Err>(Vm.apply(pack, world, input), "$input").problems.single().message
    }

    /** He may take the ticket until the script stands at [until], and the script goes on in another chat. */
    private fun offered(until: Int?): EpisodePack {
        val elsewhere = Op.Enter(OpContext.InThread(title.cast.threads[1].id))
        val ops = listOf(Op.Grant(ticket.id, GrantMode.MANUAL), elsewhere, Op.Ask(0))
        val plain = pack(listOf("alpha one"), ops, listOf(ask("exhibit", listOf(alpha), listOf(beta))))
        val limit = until?.let { mapOf("pin.$GRANT" to JsonObject(mapOf("until" to JsonPrimitive(it)))) }
        return EpisodePack(
            plain.header,
            plain.ops,
            plain.interactions,
            pins = listOf(ticket),
            direction = limit.orEmpty(),
        ).withHashes()
    }

    @Test
    fun aHandCannotDoWhatTheMomentDoesNotOffer() {
        val pack = first(ask("exhibit", listOf(alpha), listOf(beta)))
        assertEquals("An answer is required", refused(pack, Input.Dismiss(0)))
        assertEquals("Interaction has no deadline", refused(pack, Input.Timeout(0)))
        assertEquals("The pin offer is gone", refused(pack, Input.PinIt(ticket.id)))
        assertEquals("The pin offer is gone", refused(offered(until = GRANT), Input.PinIt(ticket.id)))
    }

    /** A number would otherwise name a row of a page that nobody has shown him. */
    @Test
    fun aNumberNamesOnlyWhatHeKnows() {
        val pack = first(ask("exhibit", listOf(alpha), listOf(InfoTarget(thread.id, "about"))))
        assertEquals("Target index is out of range", refused(pack, Input.Submit(0, Target.Pick(1))))
    }

    @Test
    fun aPinThatHeTookInTimeStaysHis() {
        readBack(offered(until = null), offered(until = GRANT), Input.PinIt(ticket.id), right) { world, name ->
            assertEquals(setOf(ticket.id), world.inventory.pins.keys, name)
            val there = world.threads.filterValues { chat -> chat.items.any { it is Item.PinDrop } }
            assertEquals(setOf(thread.id), there.keys, "$name: the chat in which it was offered")
        }
    }

    private companion object {
        /** The place of the offer among the instructions. */
        const val GRANT = 2
    }
}
