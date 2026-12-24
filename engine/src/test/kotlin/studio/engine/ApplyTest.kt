package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class ApplyTest {
    private val fixture = sample()
    private val base = fixture.second

    // Synthetic programs below supply their entire history, including the single terminal message.
    private val start = World.start(fixture.first.copy(seeds = null), base)
    private val end = Op.Lock("End", true)
    private val right = OptionDef("Accept", targets = listOf(Target.Pick(FIRST)))
    private val wrong =
        OptionDef(
            "Decline",
            result = ChoiceResult.WRONG,
            targets = listOf(Target.Pick(SECOND)),
            outcome = listOf(Op.Hold(SECOND)),
        )
    private val retry = InteractionDef(Presentation.TOOL, null, Resolution.RETRY, "Pick", null, listOf(right, wrong))
    private val pack = EpisodePack(base.header, listOf(Op.Ask(FIRST), end), listOf(retry))

    private fun reject(
        program: EpisodePack,
        world: World,
        input: Input,
    ) {
        val before = WorldHash.of(world)
        val result = CheckedVm.apply(program, world, input)
        val problem = result.problemsOrEmpty().single()
        assertEquals(ProblemCode.ENGINE_INPUT_INVALID, problem.code)
        assertTrue(problem.message.isNotBlank())
        assertSame(world, result.getOrNull()?.world ?: world)
        assertEquals(before, WorldHash.of(world))
    }

    @Test
    fun closedOutOfRangeUsedAndTerminalInputsPreserveWorld() {
        val ask = CheckedVm.run(pack, start)
        val win = Input.Choose(FIRST, FIRST)
        reject(pack, start, win)
        reject(pack, ask.world, Input.Choose(SECOND, FIRST))
        reject(pack, ask.world, Input.Choose(FIRST, retry.options.size))
        reject(pack, ask.world, Input.Send)
        reject(pack, ask.world, Input.Dismiss(FIRST))
        val tryAgain = Input.Choose(FIRST, SECOND)
        val tried = assertNotNull(CheckedVm.apply(pack, ask.world, tryAgain).getOrNull())
        assertTrue(tried.emits.none { it is Emit.Closed || it is Emit.Opened })
        assertEquals(ask.block, tried.block)
        assertTrue(tried.visited.isEmpty())
        reject(pack, tried.world, tryAgain)
        val done = assertNotNull(CheckedVm.apply(pack, tried.world, win).getOrNull())
        assertEquals(Block.Ended, done.block)
        reject(pack, done.world, win)
        val broken = EpisodePack(base.header, listOf(Op.Jump(FIRST)))
        reject(broken, CheckedVm.run(broken, start).world, Input.Send)
    }

    @Test
    fun proofCannotBypassAnUnacceptedOffer() {
        val pin = base.pins.first().id
        val option = OptionDef("Show", pins = listOf(pin))
        val proof = InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Proof", null, listOf(option))
        val ops = listOf(Op.Grant(pin, GrantMode.MANUAL), Op.Ask(FIRST), end)
        val program = EpisodePack(base.header, ops, listOf(proof), pins = base.pins)
        val ask = CheckedVm.run(program, start)
        val present = Input.Present(FIRST, pin)
        reject(program, ask.world, present)
        reject(program, ask.world, Input.Choose(FIRST, FIRST))
        val accepted = assertNotNull(CheckedVm.apply(program, ask.world, Input.PinIt(pin)).getOrNull())
        val done = assertNotNull(CheckedVm.apply(program, accepted.world, present).getOrNull())
        assertEquals(Block.Ended, done.block)
        val use = assertNotNull(done.world.inventory.pins[pin]).usedIn.single()
        assertEquals(ChoiceResult.RIGHT, use.result)
    }

    @Test
    fun bookmarksAndHintsLeaveTheBlockingPickOpen() {
        val thread = start.threads.keys.first()
        val from =
            start.cast.contacts
                .first { it.id != start.player }
                .id
        val ops = listOf(Op.Enter(OpContext.InThread(thread)), Op.Say(from, Body.Text("One")), Op.Ask(FIRST), end)
        val program = EpisodePack(base.header, ops, listOf(retry))
        val ask = CheckedVm.run(program, start)
        val save = Input.SavePin(thread, ask.world.seq)
        val drop = Input.DropPin(thread, ask.world.seq)
        reject(program, ask.world, drop)
        val saved = assertNotNull(CheckedVm.apply(program, ask.world, save).getOrNull())
        reject(program, saved.world, save)
        val dropped = assertNotNull(CheckedVm.apply(program, saved.world, drop).getOrNull())
        assertEquals(ask.world.inventory, dropped.world.inventory)
        val hinted = assertNotNull(CheckedVm.apply(program, dropped.world, Input.Hint(FIRST)).getOrNull())
        assertEquals(ask.block, hinted.block)
        reject(program, hinted.world, Input.Submit(FIRST, retry.options.size))
        val done = assertNotNull(CheckedVm.apply(program, hinted.world, Input.Submit(FIRST, FIRST)).getOrNull())
        assertEquals(Block.Ended, done.block)
    }

    @Test
    fun deliveredMessagesCannotBeBookmarkedAfterAnEndingOrFault() {
        val thread = start.threads.keys.first()
        val sender =
            start.cast.contacts
                .first { it.id != start.player }
                .id
        val lines = listOf(Op.Enter(OpContext.InThread(thread)), Op.Say(sender, Body.Text("One")))
        val save = Input.SavePin(thread, SECOND)
        val complete = EpisodePack(base.header, lines + end)
        val broken = EpisodePack(base.header, lines + Op.Jump(FIRST))
        val ended = CheckedVm.run(complete, start)
        val faulted = CheckedVm.run(broken, start)
        assertEquals(Block.Ended, ended.block)
        assertEquals(Block.Faulted, faulted.block)
        for (step in listOf(ended, faulted)) {
            assertEquals(
                save.seq,
                step.world.threads
                    .getValue(thread)
                    .items
                    .single()
                    .seq,
            )
        }
        reject(complete, ended.world, save)
        reject(broken, faulted.world, save)
    }

    @Test
    fun lateOptionalActionDoesNotConsumeAnotherAsk() {
        val extra = InteractionDef(Presentation.ACTION, null, Resolution.OPTIONAL, "Act", null, listOf(right))
        val program = EpisodePack(base.header, listOf(Op.Ask(FIRST), Op.Ask(SECOND), end), listOf(extra, retry))
        val ask = CheckedVm.run(program, start)
        val aside = validStep(program, ask.world, Input.Dismiss(FIRST))
        assertEquals(ask.block, aside.block)
        assertEquals(ask.world.cursor, aside.world.cursor)
        assertTrue(FIRST in aside.world.pending.optional)
        assertTrue(
            aside.world.pending
                .attempt(FIRST)
                .dismissed,
        )
        reject(program, aside.world, Input.Dismiss(FIRST))
        reject(program, ask.world, Input.Timeout(FIRST))
        val action = Input.Act(FIRST)
        val answered = validStep(program, ask.world, action)
        assertEquals(Block.NeedsChoice(SECOND), answered.block)
        assertEquals(ask.world.cursor, answered.world.cursor)
        assertTrue(
            answered.world.pending.optional
                .isEmpty(),
        )
        assertSame(answered.world, validStep(program, answered.world, action).world)
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
    }
}
