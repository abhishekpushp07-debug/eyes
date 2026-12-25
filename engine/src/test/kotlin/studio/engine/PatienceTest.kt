package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.AttemptState
import studio.engine.world.Item
import studio.engine.world.World
import studio.engine.world.grant
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.LexKeys
import studio.script.model.ir.Anchor
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class PatienceTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val source = fixture.second
    private val start = World.start(title, source)
    private val proof = source.interactions.first { it.present == Presentation.PROOF }
    private val thread = (proof.anchor as Anchor.ByText).thread
    private val inspector =
        title.cast.threads
            .single { it.id == thread }
            .members
            .single { it != start.player }
    private val pins = source.pins.take(PATIENCE).map { it.id }
    private val right = OptionDef("Win", pins = listOf(PinId("P04")), flags = listOf(FlagId("WON")))
    private val reply = Body.Text("That is not it")
    private val wrong =
        OptionDef("Try", result = ChoiceResult.WRONG, pins = pins, outcome = listOf(Op.Say(inspector, reply)))
    private val ask =
        InteractionDef(
            Presentation.PROOF,
            null,
            Resolution.PATIENCE,
            "Proof",
            Anchor.LastFromContact(thread),
            listOf(right, wrong),
        )
    private val ops =
        listOf(
            Op.Enter(OpContext.InThread(thread)),
            Op.Say(inspector, Body.Text("First")),
            Op.Ask(FIRST),
            Op.Say(inspector, Body.Text("Second")),
            Op.Ask(SECOND),
            Op.Lock("End", true),
        )
    private val pack = EpisodePack(source.header, ops, listOf(ask, ask), pins = source.pins)

    @Test
    fun threeDifferentWrongPinsExhaustInspectorAndNextProofSkipsUntilNextEpisode() {
        val held = pins.fold(start.inventory) { inventory, pin -> inventory.grant(pin, start.seq) }
        var step = CheckedVm.run(pack, start.copy(inventory = held))
        assertEquals(PATIENCE, step.world.patience[inspector])
        for ((index, pin) in pins.withIndex()) {
            assertEquals(Block.NeedsChoice(FIRST), step.block)
            step = validStep(pack, step.world, Input.Present(FIRST, pin))
            assertEquals(PATIENCE - index.inc(), step.world.patience[inspector])
            val items = step.emits.filterIsInstance<Emit.ItemAdded>()
            assertTrue(items.first().item is Item.PlayerAction)
            assertEquals(reply, (items[ONE].item as Item.Bubble).body)
        }
        assertEquals(Block.Ended, step.block)
        val closed = step.emits.indexOf(Emit.Closed(FIRST, CloseReason.EXHAUSTED))
        assertEquals(FINAL_REPLY_ITEMS, step.emits.take(closed).count { it is Emit.ItemAdded })
        assertTrue(step.world.flags.isEmpty())
        assertEquals(
            pins,
            step.world.pending
                .attempt(FIRST)
                .pins
                .toList(),
        )
        assertEquals(
            NONE,
            step.world.pending
                .attempt(SECOND)
                .tries,
        )
        assertExhausted(step, title.lexicon.getValue(LexKeys.PROOF_EXHAUSTED_DEFAULT))
        assertEquals(start.patience.removing(inspector), step.world.patience.removing(inspector))
        val next = sample(referenceId, NEXT)
        val carry = assertNotNull(step.world.result).carry
        assertEquals(PATIENCE, World.start(next.first, next.second, carry).patience[inspector])
    }

    @Test
    fun exhaustedContactUsesAuthoredLineAndCommitProofIsStillOpen() {
        val custom = Contact(inspector, "Inspector", exhausted = "Enough")
        val cast = Cast(start.cast.contacts.map { if (it.id == inspector) custom else it }, start.cast.threads)
        val depleted = start.copy(cast = cast, patience = start.patience.putting(inspector, NONE))
        assertExhausted(CheckedVm.run(pack, depleted), "Enough")
        val commit = InteractionDef(ask.present, null, Resolution.COMMIT, ask.prompt, ask.anchor, ask.options)
        val program = EpisodePack(source.header, ops, listOf(ask, commit), pins = source.pins)
        val piece = depleted.copy(inventory = start.inventory.grant(pins.first(), start.seq))
        val open = CheckedVm.run(program, piece)
        assertEquals(Block.NeedsChoice(SECOND), open.block)
        assertEquals(
            AttemptState.OPEN,
            open.world.pending
                .attempt(SECOND)
                .state,
        )
    }

    private fun assertExhausted(
        step: Step,
        text: String,
    ) {
        for (index in listOf(FIRST, SECOND)) {
            assertEquals(
                AttemptState.EXHAUSTED,
                step.world.pending
                    .attempt(index)
                    .state,
            )
            val closed = step.emits.indexOf(Emit.Closed(index, CloseReason.EXHAUSTED))
            val event = step.emits[closed.dec()] as Emit.ItemAdded
            assertEquals(OpContext.InThread(thread), event.context)
            val bubble = event.item as Item.Bubble
            assertEquals(inspector, bubble.from)
            assertEquals(Body.Text(text), bubble.body)
        }
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val PATIENCE = 3
        const val FINAL_REPLY_ITEMS = 3
        const val FIRST = 0
        const val SECOND = 1
        const val NEXT = 2
    }
}
