package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.FlagId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ResolveToolTest {
    private val pack = sample(referenceId).second
    private val index = pack.interactions.indexOfFirst { it.tool == "search" }
    private val ask = episodeOneAt { it.block == Block.NeedsChoice(index) }
    private val flag = FlagId("WHY")

    @Test
    fun theDeliveredVendorLineSuppliesTheReason() {
        val step = submitAt("16:21")
        assertTrue(flag in step.world.flags)
        assertEquals(
            FIRST,
            step.world.pending
                .attempt(index)
                .settled,
        )
    }

    @Test
    fun theVoiceNoteCommitsWithoutAReason() {
        val step = submitAt("11:41")
        assertFalse(flag in step.world.flags)
        assertEquals(
            SECOND,
            step.world.pending
                .attempt(index)
                .settled,
        )
        assertEquals(FIRST, step.world.stats.toolMisses)
    }

    @Test
    fun unrelatedMessageCostsOnlyAMiss() {
        val step = submitAt("06:42")
        assertEquals(listOf<Emit>(Emit.ToolMiss(index)), step.emits.toList())
        assertEquals(ask.block, step.block)
        assertEquals(ask.world.threads, step.world.threads)
        assertEquals(ask.world.flags, step.world.flags)
        assertEquals(SECOND, step.world.stats.toolMisses)
        assertEquals(
            SECOND,
            step.world.pending
                .attempt(index)
                .misses,
        )
    }

    @Test
    fun aCapOffersTheFallbackAndChooseStillWorks() {
        val option = OptionDef("Continue")
        val def = InteractionDef(Presentation.TOOL, null, Resolution.COMMIT, "Pick", null, listOf(option))
        val fields = JsonObject(mapOf("missLimit" to JsonPrimitive(SECOND)))
        val ops = listOf(Op.Ask(FIRST), Op.Lock("End", true))
        val program = EpisodePack(pack.header, ops, listOf(def), direction = mapOf("choice.$FIRST" to fields))
        val start = CheckedVm.run(program, World.start(sample(referenceId).first, program))
        val missed = validStep(program, start.world, Input.Submit(FIRST, Target.Text("other")))
        assertEquals(Emit.ToolMiss(FIRST, offerOptions = true), missed.emits.single())
        assertEquals(Block.Ended, validStep(program, missed.world, Input.Choose(FIRST, FIRST)).block)
    }

    private fun submitAt(clock: String): Step {
        val pin = ask.messageAt(clock)
        return validStep(pack, ask.world, Input.Submit(index, pin.thread, pin.seq))
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
    }
}

internal fun episodeOneAt(stop: (Step) -> Boolean): Step {
    val driver = EngineDriver.forTitle(referenceId)
    driver.start(EPISODE_ONE)
    val step = driver.runPolicy { fixture, state -> if (stop(state)) null else FirstRight(fixture, state) }
    check(stop(step)) { "First route ended before the requested stop" }
    return step
}

internal fun Step.messageAt(clock: String): studio.engine.world.PlayerPin =
    world.threads.entries
        .flatMap { (thread, state) ->
            state.items
                .filterIsInstance<Item.Bubble>()
                .filter { it.at?.clock?.format() == clock }
                .map { studio.engine.world.PlayerPin(thread, it.seq, world.episode.episode) }
        }.single()

private const val EPISODE_ONE = 1
