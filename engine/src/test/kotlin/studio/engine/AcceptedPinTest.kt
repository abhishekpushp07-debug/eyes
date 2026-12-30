package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op
import studio.script.model.ir.PinDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** A pin that he took in time comes back once and as his own, whatever became of the offer. */
@Suppress("MagicNumber")
internal class AcceptedPinTest : UpdateRig() {
    private val ticket = PinDef(PinId("ticket"), "Ticket", "")
    private val answer = Input.Submit(0, said("alpha one"))

    /** He may take the ticket until the script stands at [until]. */
    private fun offered(
        until: Int?,
        how: GrantMode = GrantMode.MANUAL,
    ): EpisodePack {
        val ops = listOf(Op.Grant(ticket.id, how), Op.Ask(0))
        val plain = pack(listOf("alpha one"), ops, listOf(ask("exhibit", listOf(alpha), listOf(beta))))
        val limit = until?.let { mapOf("until" to JsonPrimitive(it)) }.orEmpty()
        return EpisodePack(
            plain.header,
            plain.ops,
            plain.interactions,
            pins = listOf(ticket),
            direction = mapOf("pin.$GRANT" to JsonObject(limit + mapOf("source" to JsonPrimitive(SOURCE)))),
        ).withHashes()
    }

    /** Since then the offer closes earlier, or the script hands him the pin by itself. It comes once, with its line. */
    @Test
    fun aPinThatHeTookInTimeStaysHis() {
        for (now in listOf(offered(until = GRANT), offered(until = null, how = GrantMode.AUTO))) {
            readBack(offered(until = null), now, Input.PinIt(ticket.id), answer) { world, name ->
                val pins = world.inventory.pins
                assertEquals(mapOf(ticket.id to SOURCE), pins.mapValues { it.value.source }, name)
                val rows = world.threads[thread.id]?.items.orEmpty()
                assertEquals(1, rows.count { it is Item.PinDrop }, name)
            }
        }
    }

    /** The phone shows a pin that he took in another way than one that was given to him. */
    @Test
    fun aPinThatHeTookIsNotOneThatHeWasGiven() {
        val now = offered(until = GRANT)
        val taken = Vm.applyRecorded(now, Vm.run(now, World.start(title, now)).world, Input.PinIt(ticket.id))
        val told = assertIs<Outcome.Ok<Step>>(taken).value.emits
        assertEquals(listOf(Emit.PinGranted(ticket.id, GrantMode.MANUAL)), told.filterIsInstance<Emit.PinGranted>())
    }

    private companion object {
        /** The place of the offer among the instructions. */
        const val GRANT = 2
        const val SOURCE = "alpha one"
    }
}
