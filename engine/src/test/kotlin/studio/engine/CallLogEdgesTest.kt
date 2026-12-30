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
import studio.kernel.FlagExpr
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
        play: Input = Input.Choose(0, 0),
    ): RevealedWorld {
        val story = CallStory(ops, options)
        val pack = EpisodePack(story.pack.header, story.pack.ops, story.pack.interactions, direction = fields)
        val asked = CheckedVm.run(pack, World.start(story.title, pack))
        val world = checkNotNull(CheckedVm.apply(pack, asked.world, play).getOrNull()).world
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

    /** Two people try him one after the other, and his phone lists what he has missed. Each of them rang once. */
    @Test
    fun twoWhoRangInARowAreTwoCallsAndNotThree() {
        val rang = arrayOf(event("incoming"), event("incoming", maa))
        val both = listOf(Triple(ravi.name, Way.Missed, 1), Triple(maa.name, Way.Missed, 1))
        assertEquals(both, log(*rang, missed(), event("missed", maa)))
        assertEquals(both, log(*rang, event("missed", maa), missed()))
        // He takes hers, and afterwards the phone tells him about the other one.
        assertEquals(listOf(both.first(), Triple(maa.name, Way.Answered, 1)), log(*rang, ended(maa), missed()))
        // One line for one ring. The next one tells of another call.
        assertEquals(both + both.take(1), log(*rang, missed(), event("missed", maa), missed()))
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

    /** He took none of these. A line that says it is over, or that he missed it, makes no second call and no answer of it. */
    @Test
    fun whatHeDidWithARingIsNotChangedByItsEnd() {
        val ways = mapOf("decline" to Way.Declined, "message" to Way.Declined, "ringout" to Way.Missed)
        for ((role, way) in ways) {
            for (end in listOf(ended(), missed())) {
                assertEquals(listOf(way), settled(role, listOf(Op.Ask(0), end)), "$role, then $end")
                assertEquals(listOf(way), settled(role, listOf(Op.Ask(0)), end), "$role with $end in the answer")
            }
        }
        // Whatever has nothing to do with the phone does not take the call either, and neither does time that ran out.
        assertEquals(listOf(Way.Missed), settled("", listOf(Op.Ask(0), ended())))
        assertEquals(listOf(Way.Missed), settled("decline", listOf(Op.Ask(0), ended()), play = Input.Timeout(0)))
        assertEquals(listOf(Way.Answered), settled("answer", listOf(Op.Ask(0), ended())))
        val voice = listOf(Op.Ask(0), onTheLine, ravi.says("Zebra"), ended())
        assertEquals(listOf(Way.Answered), settled("decline", voice), "Somebody speaks")
    }

    @Test
    fun aRingThatOnlyTellsItsLengthWasTaken() {
        assertEquals(listOf(Triple(ravi.name, Way.Answered, 1)), log(event("incoming"), ended()))
    }

    /** The question may stand in a branch, and another one in the branch beside it. */
    @Test
    fun aConditionBetweenTheRingAndItsQuestionChangesNothing() {
        val never = checkNotNull(FlagExpr.parse("NEVER").getOrNull())
        val both = listOf(Op.JumpUnless(never, 4), ravi.says("Horse"), Op.Jump(5), Op.Ask(0))
        assertEquals(listOf(Way.Declined), settled("decline", both))
        assertEquals(listOf(Way.Declined), settled("decline", listOf(Op.Enter(CallLoop.home)) + Op.Ask(0)))
    }

    /** A ring, then [after], where the one question is answered with an option of this [role]. */
    private fun settled(
        role: String,
        after: List<Op>,
        inAnswer: Op? = null,
        play: Input = Input.Choose(0, 0),
    ): List<Way> {
        val ops = listOf(event("incoming")) + after
        val written = JsonArray(listOf(JsonPrimitive(role), JsonPrimitive("answer")))
        val roles = JsonObject(mapOf("call" to written, "deadline" to JsonPrimitive(8)))
        val chosen = OptionDef("Later.", outcome = listOfNotNull(inAnswer))
        val fields = mapOf("choice.${ops.indexOf(Op.Ask(0))}" to roles)
        return view(ops, listOf(chosen, option("Hello.", "taken")), fields, play).calls().map { it.way }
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

    /** Both calls are with the same person, on the same line. The other one is over when it is over. */
    @Test
    fun ofTwoCallsWithOnePersonOnlyTheKeptOneKeepsItsWords() {
        val words = listOf("Zebra", "Giraffe")
        val calls = words.map { listOf(event("incoming"), onTheLine, ravi.says(it), ended()) }
        for ((index, word) in words.withIndex()) {
            val kept = mapOf("call.${index * 4 + 1}" to JsonObject(mapOf("kept" to JsonPrimitive(true))))
            val view = view(calls.flatten() + Op.Ask(0), listOf(option("Bye.", "gone")), kept)
            assertEquals(words.map { it == word }, view.calls().map { it.kept != null })
            assertEquals(listOf(word), view.words())
        }
    }
}
