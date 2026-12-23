package studio.script.model

import kotlinx.serialization.json.Json
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class OpSerialTest {
    @Test
    @Suppress("MagicNumber")
    fun roundTripsEveryInstructionAndBody() {
        val at = StoryInstant(42)
        val ops =
            listOf(
                Op.Enter(OpContext.InScene),
                Op.Say(ContactId("player"), Body.Text("Here"), at),
                Op.Sys(SysEvent("typed", mapOf("actor" to "player"))),
                Op.Narrate(listOf("It opens.")),
                Op.Scene(PlaceId("desk"), listOf("A desk.")),
                Op.Grant(PinId("P01")),
                Op.Ask(0),
                Op.Page(0),
                Op.Lock("A light.", true),
                Op.Hold(1),
                Op.Jump(0),
                Op.JumpUnless(assertNotNull(FlagExpr.parse("FOUND").getOrNull()), 0),
            )
        val bodies =
            listOf(Body.Text("Here"), Body.Media("voice", seconds = 5), Body.Forward("a note"), Body.Doc("Receipt"))
        for (op in ops) {
            assertEquals(
                op,
                Json.decodeFromString(Op.serializer(), CanonicalJson.encode(Op.serializer(), op).decodeToString()),
                opKind(op),
            )
        }
        for (body in bodies) {
            assertEquals(
                body,
                Json.decodeFromString(
                    Body.serializer(),
                    CanonicalJson.encode(Body.serializer(), body).decodeToString(),
                ),
                bodyKind(body),
            )
        }
    }

    @Suppress("CyclomaticComplexMethod")
    private fun opKind(op: Op): String =
        when (op) {
            is Op.Enter -> "enter"
            is Op.Say -> "say"
            is Op.Sys -> "sys"
            is Op.Narrate -> "narrate"
            is Op.Scene -> "scene"
            is Op.Grant -> "grant"
            is Op.Ask -> "ask"
            is Op.Page -> "page"
            is Op.Lock -> "lock"
            is Op.Hold -> "hold"
            is Op.Jump -> "jump"
            is Op.JumpUnless -> "jumpUnless"
        }

    private fun bodyKind(body: Body): String =
        when (body) {
            is Body.Text -> "text"
            is Body.Media -> "media"
            is Body.Forward -> "forward"
            is Body.Doc -> "doc"
        }
}
