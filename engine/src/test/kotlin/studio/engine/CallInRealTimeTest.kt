package studio.engine

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.CallStory.Companion.asha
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
import studio.engine.director.FilmTrack
import studio.engine.session.CallState
import studio.engine.vm.Input
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** A call against the two other owners of time: a stretch that the phone keeps, and the film of her face. */
internal class CallInRealTimeTest {
    private val opening = listOf(atHome, maa.says("Tonight.", "21:00"))
    private val call = listOf(event("incoming"), onTheLine, ravi.says("One"), ravi.says("Two"), ravi.says("Three"))

    @Test
    fun onlyARingingPhoneWaitsInsideAStretchAndTheCallOutlivesIt() {
        val story = evening(call + listOf(atHome, maa.says("Now!", "21:20"), onTheLine, ravi.says("Four"), ended()))
        CallLoop(story).use { v ->
            v.untilRow(ONE)
            val start = v.nowMs
            v.untilRinging()
            v.pass(HALF)
            assertIs<CallState.Ringing>(v.call)
            v.answer()
            v.untilRow(THREE)
            // He goes back to his mother, and the evening does not stop for him.
            v.now { focus(CallLoop.home) }
            v.untilRow(SIX)
            assertEquals(END, v.nowMs - start)
            assertNull(v.screen.span)
            assertIs<CallState.Connected>(v.call)
            v.until { mode == DirectorMode.WAITING_FOCUS }
            assertEquals(
                CallLoop.line,
                v.screen.notices
                    .last()
                    .context,
            )
            v.answer()
            v.until { call is CallState.Ended }
        }
    }

    @Test
    fun aStretchThatEndsBehindARingLeavesItRinging() {
        CallLoop(evening(call + ended())).use { v ->
            v.untilRinging()
            v.pass(END + END)
            assertNull(v.screen.span)
            assertIs<CallState.Ringing>(v.call)
            v.answer()
            v.untilRow(THREE)
        }
    }

    @Test
    fun aQuestionOfTheRingRunsOutWithItsRingsAndTheCallIsOver() {
        val options = listOf(option("Take it", "TAKE"), option("Let it ring", "WAIT"))
        val fields =
            buildJsonObject {
                put("call", buildJsonArray { listOf("answer", "ringout").forEach { add(JsonPrimitive(it)) } })
                put("deadline", NINE_S)
                put("onTimeout", ONE)
            }
        val ops = listOf(inChat, event("incoming"), Op.Ask(NONE), event("missed"), atHome, maa.says("Dinner?"))
        CallLoop(CallStory(ops, options, mapOf("choice.$TWO" to fields))).use { v ->
            v.until { deadline != null }
            assertEquals(NINE, v.until { deadline?.untilMs?.let { it <= v.nowMs } == true })
            v.play(Input.Timeout(NONE))
            assertEquals(CallState.Idle, v.call)
            // He is told, wherever he is, and nobody waits for him to look.
            v.until { mode == DirectorMode.ENDED }
        }
    }

    /** Her clip takes three seconds for one word, and the face behind it two seconds for a pass. */
    @Test
    fun herAnswerBeginsWhereTheFaceEndsItsPass() {
        val words = listOf(ravi.says("Hello"), asha.says("Hello you"), ravi.says("So"))
        val film =
            buildJsonObject {
                put("still", "ravi")
                put("pieces", JsonArray(listOf(piece(TWO, PASS, loop = true), piece(THREE, CLIP), piece(FIVE, CLIP))))
            }
        val ops = listOf(inChat, event("incoming"), onTheLine) + words + ended()
        CallLoop(CallStory(ops, direction = mapOf("call.$TWO" to film))).use { v ->
            v.untilRinging()
            v.answer()
            assertEquals(PASS - FilmTrack.LEAD_MS, v.untilRow(TWO))
            assertEquals(CLIP, assertIs<CallState.Connected>(v.call).overMs)
            assertEquals(CLIP, v.until { ready != null })
            v.pass(HALF_PASS)
            // Her face stands still with the phone.
            v.now { pause() }
            v.pass(END)
            v.now { resume() }
            v.play(Input.Send)
            // Two words and the breath before an answer are 1,300 ms. The pass ends after 1,100, and words come before lips.
            assertEquals(HALF_PASS, v.untilRow(FOUR))
        }
    }

    private fun evening(rows: List<Op>) =
        CallStory(opening + rows, direction = mapOf("stage.$ONE" to ClockStory.stretch("21:20", END_S)))

    private fun studio.script.model.Contact.says(
        text: String,
        at: String,
    ): Op = Op.Say(id, Body.Text(text), ClockStory.clock(at))

    private fun piece(
        at: Int,
        ms: Long,
        loop: Boolean = false,
    ): JsonObject =
        buildJsonObject {
            put("at", at)
            put("clip", "clip-$at")
            put("loop", loop)
            put("ms", ms)
        }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val FOUR = 4
        const val FIVE = 5
        const val SIX = 6
        const val NINE_S = 9
        const val NINE = 9_000L
        const val PASS = 2_000L
        const val HALF_PASS = 1_000L
        const val CLIP = 3_000L
        const val HALF = 10_000L
        const val END = 20_000L
        const val END_S = 20.0
    }
}
