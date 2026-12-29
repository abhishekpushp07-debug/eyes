package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.CallStory.Companion.ended
import studio.engine.CallStory.Companion.event
import studio.engine.CallStory.Companion.onTheLine
import studio.engine.CallStory.Companion.option
import studio.engine.CallStory.Companion.ravi
import studio.engine.CallStory.Companion.says
import studio.engine.director.RevealedWorld
import studio.engine.query.CallLog.Way
import studio.engine.query.calls
import studio.engine.query.lasting
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.story.CallScript
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Calls that the plain script allows and that no table expects. */
@Suppress("MagicNumber") // The one question of the fixture and the length that its script gives the call.
internal class CallLogEdgesTest {
    private fun view(
        ops: List<Op>,
        options: List<OptionDef>,
        kept: Boolean = true,
    ): RevealedWorld {
        val story = CallStory(ops, options)
        val fields = mapOf("call.${ops.indexOf(onTheLine)}" to JsonObject(mapOf("kept" to JsonPrimitive(kept))))
        val pack = EpisodePack(story.pack.header, story.pack.ops, story.pack.interactions, direction = fields)
        val asked = CheckedVm.run(pack, World.start(story.title, pack))
        val world = checkNotNull(CheckedVm.apply(pack, asked.world, Input.Choose(0, 0)).getOrNull()).world
        return RevealedWorld(world, world.nextSeq.dec(), pack)
    }

    private fun RevealedWorld.words(): List<String> {
        val line = raw.cast.threads.single { it.kind == ThreadKind.CALL }
        return lasting(line.id).filterIsInstance<Item.Bubble>().map { (it.body as Body.Text).text }
    }

    @Test
    fun aKeptCallThatEndsInsideAnAnswerKeepsItsWords() {
        val goodbye = OptionDef("Goodbye.", outcome = listOf(ravi.says("Giraffe"), ended()))
        val ops = listOf(event("incoming"), onTheLine, ravi.says("Zebra"), Op.Ask(0))
        val view = view(ops, listOf(goodbye, option("Wait.", "stayed")))
        val pack = assertNotNull(view.pack)
        assertEquals(true, CallScript.of(view.raw.cast, pack).single().kept)
        val call = view.calls().single()
        assertEquals(Way.Answered to 52, call.way to call.seconds)
        assertEquals(
            CallScript
                .of(view.raw.cast, pack)
                .single()
                .call.thread,
            call.kept,
        )
        assertEquals(listOf("Zebra", "Giraffe"), view.words())
    }
}
