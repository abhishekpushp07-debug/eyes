package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.vm.Block
import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.AttemptState
import studio.engine.world.Cursor
import studio.engine.world.World
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ExpiryTest {
    private val sample = sample()
    private val base = sample.second
    private val initial = World.start(sample.first, base)
    private val pin = base.pins.first().id
    private val context = OpContext.InThread(initial.threads.keys.first())
    private val send = Op.Say(initial.player, Body.Text("Continue"))
    private val end = Op.Lock("End", true)
    private val expired = Emit.Closed(INDEX, CloseReason.EXPIRED)

    @Test
    fun optionalAndOfferVanishAfterThreeSendsBeforeTheClosingOp() {
        val ops =
            listOf(Op.Grant(pin, GrantMode.MANUAL), Op.Ask(INDEX)) + List(SENDS) { send } +
                listOf(Op.Enter(context), send, end)
        val point = ops.indexOfFirst { it is Op.Enter }
        val direction = mapOf("pin.$GRANT" to buildJsonObject { put("until", point) })
        val pack = EpisodePack(base.header, ops, listOf(optional(point)), pins = base.pins, direction = direction)
        var step = CheckedVm.run(pack, initial)
        repeat(SENDS) { offset ->
            assertEquals(Block.NeedsSend, step.block)
            assertEquals(point - SENDS + offset, step.world.cursor.pc)
            assertTrue(INDEX in step.world.pending.optional)
            assertTrue(pin in step.world.pending.offers)
            assertFalse(expired in step.emits)
            step = validStep(pack, step.world, Input.Send)
        }
        assertEquals(Block.NeedsSend, step.block)
        rejectProof(pack, step.world, Input.PinIt(pin))
        val events = step.emits
        assertEquals(ONE, events.count { it == expired })
        assertEquals(Emit.ContextEntered(context), events[events.indexOf(expired).inc()])
        assertEquals(
            AttemptState.EXPIRED,
            step.world.pending
                .attempt(INDEX)
                .state,
        )
        assertTrue(
            step.world.pending.optional
                .isEmpty(),
        )
        assertTrue(
            step.world.pending.offers
                .isEmpty(),
        )
    }

    @Test
    fun restoredAtBoundaryOrJumpingPastItClosesBeforeWaitingForInput() {
        val ops = listOf(Op.Ask(INDEX), send, Op.Jump(TARGET), send, send, end)
        val pack = EpisodePack(base.header, ops, listOf(optional(BOUNDARY)))
        val open = CheckedVm.run(pack, initial)
        val restored = CheckedVm.run(pack, open.world.copy(cursor = Cursor(BOUNDARY)))
        assertEquals(Block.NeedsSend, restored.block)
        assertEquals(listOf<Emit>(expired), restored.emits.toList())
        val jumped = validStep(pack, open.world, Input.Send)
        assertEquals(TARGET, jumped.world.cursor.pc)
        assertEquals(Block.NeedsSend, jumped.block)
        assertEquals(expired, jumped.emits.last())
        rejectProof(pack, jumped.world, Input.Choose(INDEX, INDEX))
    }

    private fun optional(until: Int): InteractionDef =
        InteractionDef(Presentation.CARD, null, Resolution.OPTIONAL, "Try?", null, listOf(OptionDef("Try")), until)

    private companion object {
        const val GRANT = 0
        const val INDEX = 0
        const val ONE = 1
        const val SENDS = 3
        const val BOUNDARY = 3
        const val TARGET = 4
    }
}
