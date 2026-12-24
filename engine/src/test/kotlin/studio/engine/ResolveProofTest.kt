package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.AttemptState
import studio.engine.world.Cursor
import studio.engine.world.Item
import studio.engine.world.PinUse
import studio.engine.world.World
import studio.engine.world.grant
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ResolveProofTest {
    private val sample = sample(referenceId)
    private val pack = sample.second
    private val inspector = pack.interactions.indexOfFirst { it.present == Presentation.PROOF }
    private val start by lazy { reachInspector() }

    @Test
    fun nearMissKeepsPatienceAndRightPinDeliversAllFourLines() {
        val near = validStep(pack, start, Input.Present(inspector, NEAR))
        assertEquals(Block.NeedsChoice(inspector), near.block)
        assertEquals(start.patience, near.world.patience)
        assertEquals(start.flags, near.world.flags)
        val options = pack.interactions[inspector].options
        assertReply(near, options.single { NEAR in it.pins })
        val right = validStep(pack, near.world, Input.Present(inspector, RIGHT))
        assertTrue(Emit.Closed(inspector, CloseReason.CHOSEN) in right.emits)
        val option = options.single { RIGHT in it.pins }
        assertEquals(REPLIES, option.outcome.size)
        assertReply(right, option)
        assertEquals(
            listOf(NEAR, RIGHT),
            right.world.pending
                .attempt(inspector)
                .pins
                .toList(),
        )
        val history = right.world.inventory.pins
        val episode = pack.header.episode
        assertEquals(PinUse(inspector, ChoiceResult.PARTIAL, episode), history.getValue(NEAR).usedIn.single())
        assertEquals(PinUse(inspector, ChoiceResult.RIGHT, episode), history.getValue(RIGHT).usedIn.single())
    }

    @Test
    fun unheldAndRepeatedEvidenceAreRejectedAndUnlistedEvidenceCostsOne() {
        val pin = PinId("P03")
        val input = Input.Present(inspector, pin)
        rejectProof(pack, start, input)
        val held = start.copy(inventory = start.inventory.grant(pin, start.seq))
        val missed = validStep(pack, held, input)
        assertEquals(Block.NeedsChoice(inspector), missed.block)
        val sender = assertNotNull(start.pending.attempt(inspector).anchor).contact
        val reply = missed.bubbles().single()
        assertEquals(sender, reply.from)
        assertEquals(Body.Text(sample.first.lexicon.getValue(LexKeys.PROOF_BRUSHOFF_DEFAULT)), reply.body)
        assertEquals(start.patience.getValue(sender).dec(), missed.world.patience[sender])
        assertEquals(
            PinUse(inspector, ChoiceResult.WRONG, pack.header.episode),
            missed.world.inventory.pins
                .getValue(pin)
                .usedIn
                .single(),
        )
        rejectProof(pack, missed.world, input)
        val near = validStep(pack, missed.world, Input.Present(inspector, NEAR))
        rejectProof(pack, near.world, Input.Present(inspector, NEAR))
        rejectProof(pack, near.world, Input.Choose(inspector, pack.interactions[inspector].options.lastIndex))
    }

    @Test
    fun finalProofInEpisodeFiveRecordsWhicheverListedPinIsPresented() {
        val (title, episode) = sample(referenceId, FIFTH)
        val index = episode.interactions.indexOfLast { it.present == Presentation.PROOF }
        val def = episode.interactions[index]
        assertEquals(Resolution.COMMIT, def.resolve)
        val pins = def.options.flatMap { it.pins }
        assertEquals(listOf("P21", "P10", "P29"), pins.map { it.value })
        val open = atProof(episode, World.start(title, episode), index, pins + NEAR)
        val missed = validStep(episode, open, Input.Present(index, NEAR))
        assertEquals(Block.NeedsChoice(index), missed.block)
        assertEquals(open.patience, missed.world.patience)
        assertEquals(assertNotNull(open.pending.attempt(index).anchor).contact, missed.bubbles().single().from)
        rejectProof(episode, missed.world, Input.Dismiss(index))
        for ((position, option) in def.options.withIndex()) {
            val settled = validStep(episode, missed.world, Input.Present(index, option.pins.single()))
            val used =
                settled.world.inventory.pins
                    .getValue(option.pins.single())
                    .usedIn
                    .single()
            assertEquals(FIFTH, used.episode)
            val record = settled.world.pending.attempt(index)
            assertEquals(AttemptState.RESOLVED, record.state)
            assertEquals(position, record.settled)
            assertEquals(open.flags + option.flags, settled.world.flags)
            assertEquals(open.patience, settled.world.patience)
            assertReply(settled, option)
        }
    }

    private fun reachInspector(): World {
        var step = CheckedVm.run(pack, World.start(sample.first, pack))
        repeat(INPUT_LIMIT) {
            if (step.block == Block.NeedsChoice(inspector)) return step.world
            step = validStep(pack, step.world, checkNotNull(firstRightInput(pack, step.block)))
        }
        error("Inspector proof was not reached")
    }

    private fun assertReply(
        step: Step,
        option: OptionDef,
    ) {
        val lines = option.outcome.filterIsInstance<Op.Say>()
        assertTrue(lines.isNotEmpty())
        assertEquals(lines.map { it.from to it.body }, step.bubbles().take(lines.size).map { it.from to it.body })
    }

    private fun Step.bubbles(): List<Item.Bubble> =
        emits.filterIsInstance<Emit.ItemAdded>().mapNotNull {
            it.item as? Item.Bubble
        }

    private companion object {
        val NEAR = PinId("P01")
        val RIGHT = PinId("P02")
        const val REPLIES = 4
        const val FIFTH = 5
    }
}

/** Replay the surrounding thread in a compiled episode with a controlled set of carried pins. */
internal fun atProof(
    pack: EpisodePack,
    start: World,
    index: Int,
    pins: List<PinId>,
): World {
    val pc = pack.ops.indexOfFirst { it is Op.Ask && it.interaction == index }
    val enter = pack.ops.take(pc).indexOfLast { it is Op.Enter }
    val held = pins.fold(start.inventory) { inventory, pin -> inventory.grant(pin, start.seq) }
    var step = CheckedVm.run(pack, start.copy(cursor = Cursor(enter), inventory = held))
    while (step.block == Block.NeedsSend) step = validStep(pack, step.world, Input.Send)
    assertEquals(Block.NeedsChoice(index), step.block)
    return step.world
}

internal fun rejectProof(
    pack: EpisodePack,
    world: World,
    input: Input,
) {
    val problem = CheckedVm.apply(pack, world, input).problemsOrEmpty().single()
    assertEquals(ProblemCode.ENGINE_INPUT_INVALID, problem.code)
}
