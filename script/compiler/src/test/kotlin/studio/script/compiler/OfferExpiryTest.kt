package studio.script.compiler

import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.bind.Overrides
import studio.script.compiler.lower.PackTimeline
import studio.script.compiler.lower.direct
import studio.script.model.ir.Body
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class OfferExpiryTest {
    private val player = ContactId("player")
    private val offer = Op.Grant(PinId("P01"), GrantMode.MANUAL)
    private val context = Op.Enter(OpContext.InScene)
    private val send = Op.Say(player, Body.Text("Next"))
    private val end = Op.Lock("Done", true)

    @Test
    fun standaloneOfferExpiresAtTheNextContext() {
        val ops = listOf(offer, send, context, end)
        val pack = compile(ops)
        assertEquals(JsonPrimitive(ops.indexOf(context)), pack.direction.getValue("pin.${ops.indexOf(offer)}")["until"])
    }

    @Test
    fun conditionalOfferSharesTheActionsExtendedWindow() {
        val action =
            InteractionDef(Presentation.ACTION, null, Resolution.OPTIONAL, "Go?", null, listOf(OptionDef("Go")))
        val ops = listOf(Op.Ask(INDEX), offer, context, send, end)
        val pack = compile(ops, listOf(action))
        val until = assertNotNull(pack.interactions.single().closesAt)
        assertEquals(ops.indexOf(send).inc(), until)
        assertEquals(JsonPrimitive(until), pack.direction.getValue("pin.${ops.indexOf(offer)}")["until"])
    }

    private fun compile(
        ops: List<Op>,
        interactions: List<InteractionDef> = emptyList(),
    ): PackTimeline {
        val refs = ops.indices.map { SourceRef("fixture", it.inc()) }
        return PackTimeline(ops, interactions, emptyList()).direct(Overrides(), refs, player)
    }

    private companion object {
        const val INDEX = 0
    }
}
