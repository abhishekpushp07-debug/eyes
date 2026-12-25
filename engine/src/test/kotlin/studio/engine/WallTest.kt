package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.AttemptState
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.engine.world.grant
import studio.kernel.PinId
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

/** The story waits for these proofs, but never for a piece of evidence that the player does not have. */
internal class WallTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val source = fixture.second
    private val start = World.start(title, source)
    private val thread = (source.interactions.first { it.anchor != null }.anchor as Anchor.ByText).thread
    private val contact =
        title.cast.threads
            .single { it.id == thread }
            .members
            .single { it != start.player }
    private val pieces = source.pins.take(PIECES).map { it.id }
    private val near = OptionDef("Near", result = ChoiceResult.PARTIAL, pins = listOf(pieces.last()))
    private val right = OptionDef("Right", pins = listOf(PinId("P04")))

    @Test
    fun aProofThatTheStoryWaitsForClosesWhenEverythingHasBeenShown() {
        val pack = pack(Resolution.COMMIT)
        var step = CheckedVm.run(pack, holding(pieces.dropLast(ONE)))
        for (piece in pieces.dropLast(ONE)) {
            assertEquals(Block.NeedsChoice(ASK), step.block)
            step = validStep(pack, step.world, Input.Present(ASK, piece))
        }
        assertClosed(step)
    }

    @Test
    fun aProofIsNotAskedOfEmptyHands() {
        assertClosed(CheckedVm.run(pack(Resolution.COMMIT), start))
        assertClosed(CheckedVm.run(pack(Resolution.RETRY), start))
    }

    @Test
    fun aNearMissThatWasTheLastPieceAnswersAndThenLetsTheStoryGoOn() {
        val pack = pack(Resolution.RETRY)
        val open = CheckedVm.run(pack, holding(listOf(near.pins.single())))
        assertClosed(validStep(pack, open.world, Input.Present(ASK, near.pins.single())))
    }

    /** A line that he saved himself is a piece like any other. */
    @Test
    fun aPieceSavedByHandStillCanBeShown() {
        val pack = pack(Resolution.COMMIT)
        val open = CheckedVm.run(pack, holding(pieces.take(ONE)))
        val line =
            open.world.threads
                .getValue(thread)
                .items
                .last { it is Item.Bubble }
                .seq
        val saved = validStep(pack, open.world, Input.SavePin(thread, line))
        val shown = validStep(pack, saved.world, Input.Present(ASK, pieces.first()))
        assertEquals(Block.NeedsChoice(ASK), shown.block)
        assertClosed(validStep(pack, shown.world, Input.Present(ASK, PlayerPin(thread, line, source.header.episode))))
    }

    /** The player leaves these himself. Until then he may still go and look for what he misses. */
    @Test
    fun aProofThatCanBeLeftWaitsForThePlayer() {
        val pack = pack(Resolution.PATIENCE)
        val open = CheckedVm.run(pack, holding(pieces.take(ONE)))
        val shown = validStep(pack, open.world, Input.Present(ASK, pieces.first()))
        assertEquals(Block.NeedsChoice(ASK), shown.block)
        assertEquals(Block.Ended, validStep(pack, shown.world, Input.Dismiss(ASK)).block)
    }

    private fun assertClosed(step: Step) {
        assertEquals(Block.Ended, step.block)
        assertEquals(
            listOf(Emit.Closed(ASK, CloseReason.EXHAUSTED)),
            step.emits.filterIsInstance<Emit.Closed>(),
        )
        val state =
            step.world.pending
                .attempt(ASK)
                .state
        assertEquals(AttemptState.EXHAUSTED, state)
    }

    private fun holding(pins: List<PinId>): World =
        start.copy(inventory = pins.fold(start.inventory) { held, pin -> held.grant(pin, start.seq) })

    private fun pack(resolve: Resolution): EpisodePack {
        val anchor = Anchor.LastFromContact(thread)
        val ask = InteractionDef(Presentation.PROOF, null, resolve, "Proof", anchor, listOf(right, near))
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(thread)),
                Op.Say(contact, Body.Text("First")),
                Op.Ask(ASK),
                Op.Lock("End", true),
            )
        return EpisodePack(source.header, ops, listOf(ask), pins = source.pins)
    }

    private companion object {
        const val ASK = 0
        const val ONE = 1
        const val PIECES = 3
    }
}
