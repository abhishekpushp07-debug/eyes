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
import studio.engine.query.CallLog
import studio.engine.query.CallLog.Way
import studio.engine.query.calls
import studio.engine.vm.Input
import studio.engine.world.World
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals

/** Somebody rings again, and later the phone tells him what he has missed. Every call stands in the list as itself. */
@Suppress("MagicNumber") // How often it rang, and the rows of three rings.
internal class MissedLaterTest {
    private val taken = listOf(event("incoming"), onTheLine, ravi.says("Zebra"), ended())

    /** They have talked. When Ravi rings again and nobody hears it, that is another call. */
    @Test
    fun aCallThatHeTookAndOneThatHeMissedLaterAreTwo() {
        assertEquals(listOf(Way.Answered to 1, Way.Missed to 1), log(taken + missed()))
        assertEquals(listOf(Way.Answered to 1, Way.Missed to 2), log(taken + missed(2)))
    }

    /** The first ring is over with its last line. The next missed call has nothing to do with it. */
    @Test
    fun whoeverHeRefusedAndThenMissedStandsThereTwice() {
        assertEquals(listOf(Way.Declined to 1, Way.Missed to 1), log(refused + ended() + missed()))
    }

    /** He heard one ring and refused it. How often it rang while he did not look is not told of that one. */
    @Test
    fun aRingThatHeRefusedIsCountedOnce() {
        assertEquals(listOf(Way.Declined to 1), log(refused + missed(2)))
    }

    /** Two rings and one line: it stands under the ring that it belongs to, the last one. */
    @Test
    fun theLineBelongsToTheLastOfTwoRings() {
        val rows = calls(listOf(event("incoming"), event("incoming"), missed())).map { it.rows }
        assertEquals(listOf(1..1, 2..3), rows)
    }

    /** One line may tell of several rings. The list then has those rings, and more only when the line knows of more. */
    @Test
    fun aLineThatCountsTellsOfAllTheRingsBeforeIt() {
        val twice = listOf(event("incoming"), event("incoming"))
        assertEquals(listOf(Way.Missed to 1, Way.Missed to 1), log(twice + missed(2)))
        assertEquals(listOf(Way.Missed to 1, Way.Missed to 2), log(twice + missed(3)))
        // What a line has told of is told. The next one speaks of another call.
        assertEquals(listOf(1, 1, 2), log(twice + missed(2) + missed(2)).map { it.second })
        assertEquals(listOf(1, 1, 1), log(twice + event("incoming") + missed() + missed(2)).map { it.second })
        val between = listOf(event("incoming"), event("incoming", maa), event("incoming"), missed(2))
        assertEquals(List(3) { Way.Missed to 1 }, log(between))
    }

    /** He refuses Ravi, and somebody else calls. What he misses of Ravi after that is not the ring he refused. */
    @Test
    fun aRefusedRingIsOverWithTheNextCall() {
        val hers = listOf(event("incoming", maa), ended(maa))
        assertEquals(
            listOf(Way.Declined to 1, Way.Answered to 1, Way.Missed to 1),
            log(refused + hers + missed()),
        )
        assertEquals(
            listOf(Way.Declined to 1, Way.Answered to 1, Way.Missed to 1),
            log(refused + ended(maa) + missed()),
        )
        assertEquals(listOf(Way.Declined to 1, Way.Missed to 2), log(refused + event("incoming") + missed(2)))
        // That his phone also tells him of somebody else is no call. The ring that he refused is still the last one.
        assertEquals(listOf(Way.Declined to 1, Way.Missed to 1), log(refused + event("missed", maa) + missed()))
    }

    private val refused = listOf(event("incoming"), Op.Ask(0))

    private fun missed(times: Int = 1) = event("missed", more = arrayOf("n" to "$times"))

    private fun log(ops: List<Op>) = calls(ops).map { it.way to it.times }

    /** Where he is asked about a ring, he refuses it. */
    private fun calls(ops: List<Op>): List<CallLog.Entry> {
        val roles = JsonObject(mapOf("call" to JsonArray(listOf("decline", "answer").map(::JsonPrimitive))))
        val asks = Op.Ask(0) in ops
        val options = listOf(option("Later.", "later"), option("Hello.", "taken")).filter { asks }
        val story = CallStory(ops, options, mapOf("choice.${ops.indexOf(Op.Ask(0))}" to roles).filter { asks })
        var step = CheckedVm.run(story.pack, World.start(story.title, story.pack))
        if (asks) step = checkNotNull(CheckedVm.apply(story.pack, step.world, Input.Choose(0, 0)).getOrNull())
        return RevealedWorld(step.world, step.world.nextSeq.dec(), story.pack).calls()
    }
}
