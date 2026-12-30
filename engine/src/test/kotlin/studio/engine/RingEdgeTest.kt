package studio.engine

import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.engine.CallStory.Companion.atHome
import studio.engine.CallStory.Companion.ended
import studio.engine.CallStory.Companion.event
import studio.engine.CallStory.Companion.inChat
import studio.engine.CallStory.Companion.maa
import studio.engine.CallStory.Companion.onTheLine
import studio.engine.CallStory.Companion.option
import studio.engine.CallStory.Companion.ravi
import studio.engine.CallStory.Companion.says
import studio.engine.director.DirectorMode
import studio.engine.director.TimePolicy
import studio.engine.session.CallState
import studio.engine.vm.Input
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The story asks about a ringing phone, and something else ends or changes at that very moment. */
internal class RingEdgeTest {
    private val options = listOf(option("Take it", "TAKE"), option("Let it ring", "WAIT"))
    private val rings =
        buildJsonObject {
            putJsonArray("call") { listOf("answer", "ringout").forEach { add(it) } }
            put("deadline", NINE_S)
            put("onTimeout", RINGOUT)
        }
    private val after = listOf(event("missed"), atHome, maa.says("Dinner?"))

    /** The evening is over and his phone rings on. Nobody has one second to take a call. */
    @Test
    fun aRingInTheLastSecondOfAnEveningKeepsAllItsRings() {
        val evening = listOf(atHome, says("Tonight.", "21:00"), says("Now!", "21:19"), event("incoming"), Op.Ask(ASKED))
        val fields =
            mapOf("stage.$ONE" to ClockStory.stretch("21:20", TWENTY_S), "choice.${evening.lastIndex}" to rings)
        for (taken in listOf(true, false)) {
            CallLoop(CallStory(evening + after, options, fields)).use { v ->
                v.until { deadline != null }
                assertEquals(NINE, v.screen.deadline?.remainingMs)
                v.pass(NINE - CallLoop.TICK)
                assertNull(v.screen.span)
                assertFalse(v.loop.timedOut(ASKED))
                assertIs<CallState.Ringing>(v.call)
                if (!taken) v.pass(CallLoop.TICK)
                assertEquals(!taken, v.loop.timedOut(ASKED))
                v.play(if (taken) Input.Choose(ASKED, ASKED) else Input.Timeout(ASKED))
                v.until { mode == DirectorMode.ENDED }
            }
        }
    }

    /** He asks for more time while it rings, or for no clock at all. It rings as long as he was promised. */
    @Test
    fun whoeverAsksForMoreTimeWhileItRingsHasIt() {
        val ops = listOf(atHome, event("incoming"), Op.Ask(ASKED)) + after
        CallLoop(CallStory(ops, options, mapOf("choice.2" to rings))).use { v ->
            v.until { deadline != null }
            v.pass(THREE)
            v.now { setTimePolicy(TimePolicy.Extended) }
            assertEquals((NINE - THREE) * TRIPLE, v.screen.deadline?.remainingMs)
            v.pass(THREE)
            v.now { setTimePolicy(TimePolicy.Untimed) }
            v.pass(TEN_MINUTES)
            assertIs<CallState.Ringing>(v.call)
            assertFalse(v.loop.timedOut(ASKED))
            v.now { setTimePolicy(TimePolicy.Standard) }
            v.pass(NINE - THREE - THREE / TRIPLE - 1)
            assertFalse(v.loop.timedOut(ASKED))
            v.pass(1)
            assertTrue(v.loop.timedOut(ASKED))
        }
    }

    /** Two people try him, and he takes neither. The second one rings as long as the first. */
    @Test
    fun twoWhoRingInARowBothRingToTheEnd() {
        CallLoop(CallStory(listOf(atHome, event("incoming"), event("incoming", maa)) + after)).use { v ->
            for (who in listOf(ravi, maa)) {
                v.until { call == CallState.Ringing(who.id, answers = false) }
                v.now { hurry() }
                v.pass(TWO_RINGS - CallLoop.TICK)
                assertEquals<Any>(CallState.Ringing(who.id, answers = false), v.call)
            }
            v.until { mode == DirectorMode.ENDED }
            assertEquals(CallState.Idle, v.call)
        }
    }

    /**
     * The phone dies while she speaks. A save does not say where he was before: the page under the call does, as soon as the
     * phone is back, and then the call takes him on the line again. Without a page he is nowhere, and the story still goes on.
     */
    @Test
    fun aCallThatOutlivesThePhoneTakesHimBackToThePageUnderIt() {
        val words = listOf(onTheLine, ravi.says("Yes?"), ravi.says("Come home"), ended(), atHome, maa.says("Dinner?"))
        val story = CallStory(listOf(inChat, event("incoming")) + words)
        val (point, step) =
            CallLoop(story).use { v ->
                v.untilRinging()
                v.answer()
                v.untilRow(FIRST_WORD)
                v.loop.snapshot() to v.step
            }
        for (page in listOf(CallLoop.chat, CallLoop.home, null)) {
            CallLoop(story, point, step).use { v ->
                assertEquals(CallLoop.line, v.screen.focus)
                if (page != null) v.now { focus(page) }
                v.answer()
                assertIs<CallState.Connected>(v.call)
                v.until { call == CallState.Idle }
                assertEquals(page, v.screen.focus)
                v.finish()
            }
        }
    }

    private fun says(
        text: String,
        at: String,
    ): Op = Op.Say(maa.id, Body.Text(text), ClockStory.clock(at))

    private companion object {
        const val ASKED = 0
        const val ONE = 1
        const val RINGOUT = 1
        const val FIRST_WORD = 2
        const val NINE_S = 9
        const val NINE = 9_000L
        const val THREE = 3_000L
        const val TRIPLE = 3
        const val TWO_RINGS = 6_000L
        const val TWENTY_S = 20.0
        const val TEN_MINUTES = 600_000L
    }
}
