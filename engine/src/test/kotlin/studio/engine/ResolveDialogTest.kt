package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.vm.Block
import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.ProblemCode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class ResolveDialogTest {
    private val fixture = sample(referenceId)
    private val pack = fixture.second
    private val flag = FlagId("TIMEOUT")

    @Test
    fun bothPermissionButtonsDeliverTheCompiledResponse() {
        val index = pack.interactions.indexOfFirst { it.present == Presentation.DIALOG }
        val ask = episodeOneAt { it.block == Block.NeedsChoice(index) }
        val options = pack.interactions[index].options
        assertEquals(BUTTONS, options.size)
        for ((position, option) in options.withIndex()) {
            val step = validStep(pack, ask.world, Input.Choose(index, position))
            val items = step.emits.filterIsInstance<Emit.ItemAdded>().map { it.item }
            assertEquals(
                position,
                step.world.pending
                    .attempt(index)
                    .settled,
            )
            when (val expected = option.outcome.single()) {
                is Op.Say -> assertEquals(expected.body, items.filterIsInstance<Item.Bubble>().first().body)
                is Op.Narrate -> assertEquals(expected.beats, items.filterIsInstance<Item.Narration>().first().beats)
                else -> error("The permission response is missing")
            }
        }
        val issue = CheckedVm.apply(pack, ask.world, Input.Timeout(index)).problemsOrEmpty().single()
        assertEquals(ProblemCode.ENGINE_INPUT_INVALID, issue.code)
    }

    @Test
    fun markedDeadlineSettlesThroughTheOptionAndReplays() {
        val program = timed(marked = true)
        val start = World.start(fixture.first, program)
        val ask = CheckedVm.run(program, start)
        val input = Input.Timeout(FIRST)
        val done = validStep(program, ask.world, input)
        assertTrue(flag in done.world.flags)
        assertTrue(Emit.Closed(FIRST, CloseReason.CHOSEN) in done.emits)
        assertEquals(
            FIRST,
            done.world.pending
                .attempt(FIRST)
                .settled,
        )
        val replay = Replayer.replay(program, start, Journal().append(input))
        assertEquals(done, assertIs<ReplayResult.Finished>(replay).step)
    }

    @Test
    fun unmarkedDeadlineJustClosesAndContinues() {
        val program = timed(marked = false)
        val ask = CheckedVm.run(program, World.start(fixture.first, program))
        val done = validStep(program, ask.world, Input.Timeout(FIRST))
        assertEquals(Block.Ended, done.block)
        assertEquals(ask.world.flags, done.world.flags)
        assertEquals(Emit.Closed(FIRST, CloseReason.TIMED_OUT), done.emits.first())
    }

    /** The purse of an examination has no real seconds. The option it leads to is enough. */
    @Test
    fun anAnswerForTheTimeNeedsNoClock() {
        val program = timed(marked = true, clock = false)
        val ask = CheckedVm.run(program, World.start(fixture.first, program))
        assertTrue(flag in validStep(program, ask.world, Input.Timeout(FIRST)).world.flags)
        val waiting = timed(marked = false, clock = false)
        val open = CheckedVm.run(waiting, World.start(fixture.first, waiting))
        val issue = CheckedVm.apply(waiting, open.world, Input.Timeout(FIRST)).problemsOrEmpty().single()
        assertEquals(ProblemCode.ENGINE_INPUT_INVALID, issue.code)
    }

    /** A wrong answer may be given again. Whoever picks the answer for the end is done, as if the time were over. */
    @Test
    fun whoeverPicksTheAnswerForTheEndHasGivenUp() {
        for ((marked, block) in listOf(true to Block.Ended, false to Block.NeedsChoice(FIRST))) {
            val program = timed(marked, clock = false, again = true)
            val ask = CheckedVm.run(program, World.start(fixture.first, program))
            assertEquals(block, validStep(program, ask.world, Input.Choose(FIRST, FIRST)).block)
        }
    }

    private fun timed(
        marked: Boolean,
        clock: Boolean = true,
        again: Boolean = false,
    ): EpisodePack {
        val fields =
            buildMap {
                if (clock) put("deadline", JsonPrimitive(SECONDS))
                if (marked) put("onTimeout", JsonPrimitive(FIRST))
            }
        val later =
            if (again) OptionDef("Later", result = ChoiceResult.WRONG) else OptionDef("Later", flags = listOf(flag))
        val resolve = if (again) Resolution.RETRY else Resolution.COMMIT
        val options = listOf(later, OptionDef("Now"))
        val def = InteractionDef(Presentation.DIALOG, null, resolve, "Now?", null, options)
        val ops = listOf(Op.Ask(FIRST), Op.Lock("End", true))
        return EpisodePack(pack.header, ops, listOf(def), direction = mapOf("choice.$FIRST" to JsonObject(fields)))
    }

    private companion object {
        const val FIRST = 0
        const val BUTTONS = 2
        const val SECONDS = 10
    }
}
