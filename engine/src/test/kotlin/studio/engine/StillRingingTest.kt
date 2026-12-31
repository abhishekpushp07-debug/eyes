package studio.engine

import studio.engine.CallStory.Companion.atHome
import studio.engine.CallStory.Companion.ended
import studio.engine.CallStory.Companion.event
import studio.engine.CallStory.Companion.maa
import studio.engine.CallStory.Companion.onTheLine
import studio.engine.CallStory.Companion.option
import studio.engine.CallStory.Companion.ravi
import studio.engine.CallStory.Companion.says
import studio.engine.director.DirectorMode
import studio.engine.session.CallState
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Twenty minutes of an evening in twenty seconds, and in the middle of them his phone rings. */
@Suppress("MagicNumber") // One millisecond, one row and one option.
internal class StillRingingTest {
    private val opening = listOf(atHome, maa.says("Tonight.", "21:00"), event("incoming"))
    private val after = listOf(atHome, maa.says("Dinner?", "21:20"))

    /**
     * On the line he speaks first. The evening ends while the phone still rings. He has seen no question and heard no
     * voice, so nobody may have answered for him when he takes the call.
     */
    @Test
    fun aQuestionBehindTheRingWaitsWithTheRing() {
        val talk = listOf(onTheLine, Op.Ask(ASKED), ravi.says("Good"), ended())
        val clock = "choice.${opening.size + 1}" to ClockStory.seconds(EIGHT_S, onTimeout = 1)
        val story = evening(opening + talk + after, clock)
        CallLoop(story).use { v ->
            v.until { call is CallState.Ringing && mode == DirectorMode.IDLE }
            v.pass(END + END)
            assertIs<CallState.Ringing>(v.call)
            assertFalse(v.loop.timedOut(ASKED), "It ran out behind the ring")
            v.answer()
            v.until { deadline != null }
            assertEquals(EIGHT, v.screen.deadline?.remainingMs)
        }
    }

    /** Nobody asks him anything: she rings, and a minute later she has given up. It has still rung twice. */
    @Test
    fun aRingInVainRingsTwiceAlsoWhenTheEveningIsInAHurry() {
        val rows = opening + event("missed") + maa.says("Well?", "21:01") + after
        CallLoop(evening(rows)).use { v ->
            v.until { call is CallState.Ringing }
            assertEquals(TWO_RINGS, v.until { call == CallState.Idle })
        }
    }

    /** Whoever takes the call a second before the evening is over has no less time than somebody a second later. */
    @Test
    fun whoeverTakesTheCallInTheLastSecondHasTheWholeTimeToAnswer() {
        val talk = listOf(onTheLine, Op.Ask(ASKED), ravi.says("Good"), ended())
        val clock = "choice.${opening.size + 1}" to ClockStory.seconds(EIGHT_S, onTimeout = 1)
        val story = evening(opening + talk + after, clock)
        val (point, step) =
            CallLoop(story).use { v ->
                v.until { call is CallState.Ringing && mode == DirectorMode.IDLE }
                v.pass(checkNotNull(v.screen.span?.untilMs) - v.nowMs - SECOND)
                v.answer()
                assertEquals(EIGHT, v.screen.deadline?.remainingMs)
                v.loop.snapshot() to v.step
            }
        // The phone dies while he thinks. She is on the line when it is back, and he has the same time.
        CallLoop(story, point, step).use { v ->
            assertIs<CallState.Connected>(v.call)
            assertEquals(EIGHT, v.screen.deadline?.remainingMs)
            v.pass(EIGHT - 1)
            assertFalse(v.loop.timedOut(ASKED), "It died with the evening")
            v.pass(1)
            assertTrue(v.loop.timedOut(ASKED))
        }
    }

    /** He can take neither a ring without an end nor his own call. Then the evening ends the question. */
    @Test
    fun aQuestionBehindACallThatHeCannotTakeEndsWithTheEvening() {
        for (call in listOf("incoming", "dialing")) {
            val rows = opening.dropLast(1) + event(call) + onTheLine + Op.Ask(ASKED)
            val clock = "choice.${rows.lastIndex}" to ClockStory.seconds(EIGHT_S, onTimeout = 1)
            CallLoop(evening(rows + after, clock)).use { v ->
                v.untilRow(OPENS)
                v.pass(END)
                assertTrue(v.loop.timedOut(ASKED), "Still ${v.call}")
            }
        }
    }

    /** What was due while it rang comes at once when it is over, and what is due later is not late. */
    @Test
    fun aRingInVainMovesOnlyWhatWasDueWhileItRang() {
        val rows = opening + event("missed") + maa.says("Well?", "21:01") + maa.says("So?", "21:10") + after
        CallLoop(evening(rows)).use { v ->
            v.untilRow(OPENS)
            val start = v.nowMs
            v.until { call is CallState.Ringing }
            v.until { call == CallState.Idle }
            assertEquals(NOTHING, v.untilRow(WELL))
            v.untilRow(WELL + 1)
            assertEquals(END / 2, v.nowMs - start)
            v.untilRow(WELL + 2)
            assertEquals(END, v.nowMs - start)
        }
    }

    /** The evening ends while it rings, and he looks elsewhere. Its last message comes by itself all the same. */
    @Test
    fun aRingThatOutlivesTheEveningLeavesItsLastMessageOnTime() {
        val rows = opening.dropLast(1) + maa.says("Now!", "21:19") + event("incoming") + event("missed") + after
        val (point, step) =
            CallLoop(evening(rows)).use { v ->
                v.untilRow(OPENS)
                v.now { focus(CallLoop.chat) }
                v.until { call is CallState.Ringing }
                v.pass(SECOND + SECOND)
                assertIs<CallState.Ringing>(v.call)
                v.loop.snapshot() to v.step
            }
        CallLoop(evening(rows), point, step).use { v ->
            assertEquals(TWO_RINGS - SECOND - SECOND, v.until { call == CallState.Idle })
            assertEquals(NOTHING, v.until { mode == DirectorMode.HOLDING || mode == DirectorMode.ENDED })
            assertEquals(rows.count { it !is Op.Enter }, v.screen.revealed)
        }
    }

    private fun evening(
        rows: List<Op>,
        vararg more: Pair<String, kotlinx.serialization.json.JsonObject>,
    ): CallStory {
        val options = listOf(option("Hello", "HELLO"), option("Not now", "SILENT")).filter { Op.Ask(ASKED) in rows }
        return CallStory(rows, options, mapOf("stage.1" to ClockStory.stretch("21:20", END_S)) + more)
    }

    private fun studio.script.model.Contact.says(
        text: String,
        at: String,
    ): Op = Op.Say(id, Body.Text(text), ClockStory.clock(at))

    private companion object {
        const val ASKED = 0
        const val OPENS = 1
        const val WELL = 4
        const val NOTHING = 0L
        const val SECOND = 1_000L
        const val EIGHT_S = 8
        const val EIGHT = 8_000L
        const val TWO_RINGS = 6_000L
        const val END = 20_000L
        const val END_S = 20.0
    }
}
