package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Invariants
import studio.engine.world.World
import studio.engine.world.grant
import studio.kernel.ContactId
import studio.kernel.ProblemCode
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
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class VmBoundaryTest {
    private val fixture = sample()
    private val base = fixture.second
    private val papers = sample(episode = LATER).second.pins
    private val start = World.start(fixture.first, base)
    private val end = Op.Lock("End", true)
    private val pin = base.pins.first().id
    private val other = base.pins.last().id
    private val thread =
        start.cast.threads
            .first { it.members.any { id -> id != start.player } }
            .id

    @Test
    fun instructionBudgetIncludesEndingLock() {
        val jumps = List(MAX_OPS_PER_INPUT) { Op.Jump(it.inc()) }
        val tooMany = EpisodePack(base.header, jumps + end)
        val stopped = CheckedVm.run(tooMany, start)
        assertEquals(MAX_OPS_PER_INPUT, stopped.visited.size)
        assertEquals(ProblemCode.ENGINE_RUNAWAY, stopped.world.fault?.code)
        assertSame(start, stopped.lastGood)
        val justEnough = EpisodePack(base.header, jumps.dropLast(ONE) + end)
        assertEquals(Block.Ended, CheckedVm.run(justEnough, start).block)
    }

    @Test
    fun illegalOutcomeAndUnknownSpeakerKeepTheLastCheckpoint() {
        val option = OptionDef("Try", outcome = listOf(end))
        val choice = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Pick", null, listOf(option))
        val pack = EpisodePack(base.header, listOf(Op.Ask(FIRST), end), listOf(choice))
        val ask = CheckedVm.run(pack, start)
        val interrupted = assertNotNull(CheckedVm.apply(pack, ask.world, Input.Choose(FIRST, FIRST)).getOrNull())
        assertEquals(ProblemCode.ENGINE_OP_INVALID, interrupted.world.fault?.code)
        assertSame(ask.world, interrupted.lastGood)
        val invalid = Op.Say(ContactId("unknown-contact"), Body.Text("Test"))
        val broken = EpisodePack(base.header, listOf(invalid, end))
        assertEquals(Block.Faulted, CheckedVm.run(broken, start).block)
    }

    @Test
    fun distinctUnlistedEvidenceSpendsPatienceAndExhaustsAtZero() {
        val pack = proof(Anchor.LastFromContact(thread))
        val unlisted =
            papers
                .map { it.id }
                .filterNot { it == pin }
                .take(start.proof.patience)
        assertEquals(start.proof.patience, unlisted.size)
        val held = unlisted.fold(start.inventory) { inventory, id -> inventory.grant(id, start.seq) }
        var step = CheckedVm.run(pack, start.copy(inventory = held))
        for ((attempt, evidence) in unlisted.withIndex()) {
            step = validStep(pack, step.world, Input.Present(FIRST, evidence))
            rejectProof(pack, step.world, Input.Present(FIRST, evidence))
            assertTrue(Invariants.check(pack, step.world).isEmpty())
            val change = assertIs<Emit.PatienceChanged>(step.emits.first())
            assertEquals(start.proof.patience - attempt.inc(), change.left)
            assertEquals(change.left, step.world.patience[change.contact])
        }
        assertEquals(Block.Ended, step.block)
        assertEquals(start.proof.patience, step.world.stats.unlistedPins)
    }

    @Test
    fun listedPartialKeepsTheRightPinAvailable() {
        val pack = proof(Anchor.ByText(thread, "Message"), partial = true)
        val ask = CheckedVm.run(pack, start)
        val partial = assertNotNull(CheckedVm.apply(pack, ask.world, Input.Present(FIRST, other)).getOrNull())
        assertTrue(Invariants.check(pack, partial.world).isEmpty())
        assertEquals(ask.block, partial.block)
        val dismissed = assertNotNull(CheckedVm.apply(pack, partial.world, Input.Dismiss(FIRST)).getOrNull())
        assertEquals(Block.Ended, dismissed.block)
        val done = assertNotNull(CheckedVm.apply(pack, partial.world, Input.Present(FIRST, pin)).getOrNull())
        assertEquals(Block.Ended, done.block)
        assertEquals(ONE, done.world.stats.proofsRight)
        assertEquals(ONE, done.world.stats.proofsPartial)
    }

    private fun proof(
        anchor: Anchor,
        partial: Boolean = false,
    ): EpisodePack {
        val right = OptionDef("Show", pins = listOf(pin))
        val near = OptionDef("Maybe", result = ChoiceResult.PARTIAL, pins = listOf(other))
        val options = if (partial) listOf(right, near) else listOf(right)
        val ask = InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Proof", anchor, options)
        val ops = listOf(Op.Enter(OpContext.InThread(thread)), Op.Grant(pin), Op.Grant(other), Op.Ask(FIRST), end)
        return EpisodePack(base.header, ops, listOf(ask), pins = papers)
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val LATER = 2
    }
}
