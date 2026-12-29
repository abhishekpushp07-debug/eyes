package studio.engine

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.CallStory.Companion.ended
import studio.engine.CallStory.Companion.event
import studio.engine.CallStory.Companion.maa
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
        fields: Map<String, JsonObject>,
    ): RevealedWorld {
        val story = CallStory(ops, options)
        val pack = EpisodePack(story.pack.header, story.pack.ops, story.pack.interactions, direction = fields)
        val asked = CheckedVm.run(pack, World.start(story.title, pack))
        val world = checkNotNull(CheckedVm.apply(pack, asked.world, Input.Choose(0, 0)).getOrNull()).world
        return RevealedWorld(world, world.nextSeq.dec(), pack)
    }

    /** Who, how and how often, of an evening in which nobody is asked anything. */
    private fun log(vararg ops: Op): List<Triple<String, Way, Int>> {
        val story = CallStory(ops.toList())
        val world = CheckedVm.run(story.pack, World.start(story.title, story.pack)).world
        return RevealedWorld(world, world.nextSeq.dec(), story.pack).calls().map { Triple(it.who, it.way, it.times) }
    }

    private fun missed(times: Int = 1) = event("missed", more = arrayOf("n" to "$times"))

    /** An end without its call happened off the screen. It is hers, whoever rang before. */
    @Test
    fun aRingThatNobodyTookNeverSwallowsTheCallOfSomebodyElse() {
        val herCall = Triple(maa.name, Way.Answered, 1)
        assertEquals(listOf(Triple(ravi.name, Way.Missed, 1), herCall), log(event("incoming"), ended(maa)))
        assertEquals(listOf(Triple(ravi.name, Way.NoAnswer, 1), herCall), log(event("dialing"), ended(maa)))
        assertEquals(
            listOf(Triple(maa.name, Way.Missed, 1), Triple(ravi.name, Way.Answered, 1)),
            log(event("incoming", maa), onTheLine, ravi.says("Zebra"), ended()),
        )
    }

    @Test
    fun aRingAndTheLineThatSaysHeMissedItAreOneCall() {
        assertEquals(listOf(Triple(ravi.name, Way.Missed, 1)), log(event("incoming"), missed()))
        assertEquals(listOf(Triple(ravi.name, Way.Missed, 3)), log(event("incoming"), missed(3)))
        // After that the ring is over. What follows is another call, and so is one that somebody else missed.
        assertEquals(
            listOf(Triple(ravi.name, Way.Missed, 1), Triple(ravi.name, Way.Answered, 1)),
            log(event("incoming"), missed(), ended()),
        )
        assertEquals(
            listOf(Triple(maa.name, Way.Missed, 1), Triple(ravi.name, Way.Missed, 1)),
            log(event("incoming", maa), missed()),
        )
    }

    /** He has decided. Nobody rang in vain. */
    @Test
    fun aRingThatHeAnswersWithAMessageIsNoMissedCall() {
        for (role in listOf("decline", "message")) {
            val roles = JsonArray(listOf(JsonPrimitive(role), JsonPrimitive("answer")))
            val fields = JsonObject(mapOf("call" to roles))
            val ops = listOf(event("incoming"), Op.Ask(0))
            val view =
                view(
                    ops,
                    listOf(option("Later.", "later"), option("Hello.", "taken")),
                    mapOf("choice.1" to fields),
                )
            assertEquals(listOf(Way.Declined), view.calls().map { it.way }, role)
        }
    }

    private fun RevealedWorld.words(): List<String> {
        val line = raw.cast.threads.single { it.kind == ThreadKind.CALL }
        return lasting(line.id).filterIsInstance<Item.Bubble>().map { (it.body as Body.Text).text }
    }

    @Test
    fun aKeptCallThatEndsInsideAnAnswerKeepsItsWords() {
        val goodbye = OptionDef("Goodbye.", outcome = listOf(ravi.says("Giraffe"), ended()))
        val ops = listOf(event("incoming"), onTheLine, ravi.says("Zebra"), Op.Ask(0))
        val kept = mapOf("call.1" to JsonObject(mapOf("kept" to JsonPrimitive(true))))
        val view = view(ops, listOf(goodbye, option("Wait.", "stayed")), kept)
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
