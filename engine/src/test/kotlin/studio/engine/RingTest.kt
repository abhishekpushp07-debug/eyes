package studio.engine

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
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
import studio.engine.director.Pace
import studio.engine.session.CallState
import studio.engine.vm.Input
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What happens on the phone before anybody speaks. */
internal class RingTest {
    private val ringing = CallState.Ringing(ravi.id)
    private val pickedUp = CallState.Connected(ravi.id, NONE, null)
    private val lapse = CallState.Connected(ravi.id, NONE, null, LENGTH, LAPSE)
    private val before = listOf(inChat, event("incoming"), onTheLine)
    private val after = listOf(ended(), atHome, maa.says("Dinner?"))

    @Test
    fun aRingThatLeadsNowhereRingsTwiceAndNobodyCanHurryIt() {
        val roads =
            listOf(
                listOf(event("missed"), atHome, maa.says("Dinner?")),
                listOf(atHome, maa.says("Is that your phone?")),
                emptyList(),
            )
        for (road in roads) {
            CallLoop(CallStory(listOf(inChat, event("incoming")) + road)).use { v ->
                v.until { call is CallState.Ringing }
                v.now { setPace(Pace.FAST) }
                v.now { hurry() }
                // To open the line of somebody who has no words does not take the call.
                v.answer()
                v.pass(TWO_RINGS - CallLoop.TICK)
                assertEquals(ringing.copy(answers = false) to RING, v.call to v.screen.revealed)
                v.now { focus(CallLoop.home) }
                v.until { mode == DirectorMode.ENDED }
                assertEquals(CallState.Idle, v.call)
            }
        }
    }

    @Test
    fun nobodyElseTakesACallOfWhichOnlyTheLengthIsTold() {
        CallLoop(CallStory(listOf(inChat, event("incoming")) + after)).use { v ->
            v.untilRinging()
            v.now { hurry() }
            v.pass(TEN_MINUTES)
            assertEquals(ringing to RING, v.call to v.screen.revealed)
            assertEquals<Any?>(CallLoop.line, v.screen.nudge?.context)
            val notice = v.screen.notices.single()
            assertEquals(CallLoop.line, notice.context)
            assertNull(notice.seq, "It says who calls, and no word of what comes")
            v.answer()
            assertEquals(pickedUp, v.call)
            v.until { call == lapse }
            assertEquals(LAPSE, v.until { call is CallState.Ended })
            v.until { call == CallState.Idle }
            assertEquals(CallLoop.home, v.screen.focus, "He is where he was before he took it")
            v.until { mode == DirectorMode.ENDED }
        }
        // Whoever takes it at the first ring does not hear the second one.
        CallLoop(CallStory(listOf(inChat, event("incoming")) + after)).use { v ->
            v.untilRow(RING)
            v.answer()
            v.until { call == lapse }
            assertTrue(v.nowMs < TWO_RINGS)
        }
    }

    @Test
    fun aSavedRingOfSuchACallStillWaitsForHim() {
        val story = CallStory(listOf(inChat, event("incoming")) + after)
        for (taken in listOf(false, true)) {
            val (point, step) =
                CallLoop(story).use { v ->
                    v.untilRinging()
                    if (taken) v.answer()
                    v.loop.snapshot() to v.step
                }
            CallLoop(story, point, step).use { v ->
                v.pass(if (taken) TWO_RINGS else TEN_MINUTES)
                assertEquals(if (taken) CallState.Idle else ringing, v.call)
                v.finish()
            }
        }
    }

    @Test
    fun aCallThatHePlacesPassesByItself() {
        CallLoop(CallStory(listOf(inChat, event("dialing")) + after + before + ravi.says("Hi"))).use { v ->
            v.now { focus(CallLoop.chat) }
            v.untilRow(RING)
            assertEquals(TWO_RINGS, v.until { call is CallState.Connected })
            assertEquals(lapse, v.call)
            assertEquals(LAPSE, v.until { call is CallState.Ended })
        }
        // A note says why there were no words. It was no conversation.
        val rangOut = event("ended", ravi, "dur" to CallStory.LENGTH, "note" to "it rang out")
        CallLoop(CallStory(listOf(inChat, event("dialing"), rangOut) + before + ravi.says("Hi") + after)).use { v ->
            v.now { focus(CallLoop.chat) }
            v.until { call is CallState.Ended }
            assertTrue(v.seen.none { it.state.call is CallState.Connected })
        }
    }

    @Test
    fun aDialWaitsForHisHandAndTheOtherEndAnswersByItself() {
        val stage = mapOf("stage.$ONE" to JsonObject(mapOf("hand" to JsonPrimitive("call"))))
        val dial = listOf(inChat, event("dialing"), onTheLine, ravi.says("Yes?"))
        CallLoop(CallStory(dial + after, direction = stage)).use { v ->
            v.pass(TEN_MINUTES)
            assertEquals(NONE_YET to DirectorMode.WAITING_FOCUS, v.screen.revealed to v.screen.mode)
            assertEquals(
                CallLoop.line,
                v.screen.notices
                    .single()
                    .context,
            )
            v.answer()
            assertEquals(CallState.Dialing(ravi.id), v.call)
            assertEquals(TWO_RINGS + ANSWER, v.untilRow(FIRST_WORD))
        }
        // Without the mark it dials in Ravi's chat, as the script says.
        CallLoop(CallStory(dial + after)).use { v ->
            v.until { mode == DirectorMode.WAITING_FOCUS }
            assertEquals(
                CallLoop.chat,
                v.screen.notices
                    .single()
                    .context,
            )
        }
    }

    @Test
    fun aChoiceOnTheRingingScreenIsThereAtOnceAndCountsAtOnce() {
        val labels = listOf("Take it", "Not now", "Write", "Let it ring")
        val roles = listOf("answer", "decline", "message", "ringout")
        val options = labels.zip(roles) { label, role -> option(label, role.uppercase()) }
        val fields = JsonObject(mapOf("call" to JsonArray(roles.map(::JsonPrimitive))))
        val ops = listOf(inChat, event("incoming"), Op.Ask(NONE_YET), onTheLine, ravi.says("Yes")) + after
        for (index in roles.indices) {
            CallLoop(CallStory(ops, options, mapOf("choice.$TWO" to fields))).use { v ->
                v.until { mode == DirectorMode.IDLE }
                assertEquals(ringing to CallLoop.home, v.call to v.screen.focus)
                v.pass(TEN_MINUTES)
                // The hand on the screen is the choice. The line itself is not open yet.
                v.answer()
                assertEquals(ringing, v.call)
                v.play(Input.Choose(NONE_YET, index))
                if (index == NONE_YET) {
                    assertEquals(pickedUp to CallLoop.line, v.call to v.screen.focus)
                    assertEquals(ANSWER, v.until { (call as? CallState.Connected)?.speaking == ravi.id })
                } else {
                    assertEquals(CallState.Idle, v.call)
                }
            }
        }
    }

    /** Who picks up says the first word. What he says is no answer to the ring, so its time begins on the line. */
    @Test
    fun aQuestionOnTheLineWaitsUntilHeHasTakenTheCall() {
        val options = listOf("Hello?", "Who is it?").map { option(it, it.take(THREE), spoken = true) }
        val limit = mapOf("choice.$THREE" to JsonObject(mapOf("deadline" to JsonPrimitive(EIGHT))))
        val ops = listOf(inChat, event("incoming"), onTheLine, Op.Ask(NONE_YET), ravi.says("It's me")) + after
        CallLoop(CallStory(ops, options, limit)).use { v ->
            v.until { mode == DirectorMode.IDLE }
            v.pass(TEN_MINUTES)
            assertEquals(ringing to null, v.call to v.screen.deadline)
            v.answer()
            assertEquals(pickedUp to CallLoop.line, v.call to v.screen.focus)
            assertEquals(EIGHT_SECONDS, v.screen.deadline?.remainingMs)
            v.pass(ANSWER)
            v.play(Input.Choose(NONE_YET, NONE_YET))
            v.until { (call as? CallState.Connected)?.speaking == ravi.id }
            v.finish()
        }
    }

    /** In the night the phone lies there locked. He takes the call, and afterwards it lies there as before. */
    @Test
    fun aLockedPhoneCanBeAnsweredAndStaysLocked() {
        val limit = mapOf("choice.$FOUR" to JsonObject(mapOf("deadline" to JsonPrimitive(EIGHT))))
        val words = listOf(onTheLine, ravi.says("Who is it?"), Op.Ask(NONE_YET))
        val options = listOf(option("Me", "ME"), option("Nobody", "NOBODY"))
        CallLoop(CallStory(listOf(inChat, event("incoming")) + words + after, options, limit), locked = true).use { v ->
            v.untilRinging()
            v.now { focus(CallLoop.chat) }
            assertEquals(null to ringing, v.screen.focus to v.call)
            v.answer()
            assertEquals(CallLoop.line to pickedUp, v.screen.focus to v.call)
            v.until { deadline != null }
            assertEquals(v.nowMs + EIGHT_SECONDS, v.screen.deadline?.untilMs)
            v.now { focus(null) }
            assertEquals(null, v.screen.focus)
            v.answer()
            v.play(Input.Choose(NONE_YET, NONE_YET))
            v.until { call == CallState.Idle }
            assertEquals(null to true, v.screen.focus to v.screen.locked)
        }
    }

    @Test
    fun aLineWithoutARingRingsAsWell() {
        CallLoop(CallStory(listOf(onTheLine, ravi.says("It's me")) + after)).use { v ->
            v.untilRinging()
            assertEquals(ringing to NONE_YET, v.call to v.screen.revealed)
            assertNotNull(v.screen.callScript)
            v.answer()
            assertEquals(ANSWER, v.untilRow(RING))
        }
    }

    private companion object {
        const val NONE = 0L
        const val NONE_YET = 0
        const val RING = 1
        const val FIRST_WORD = 2
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val FOUR = 4
        const val EIGHT = 8
        const val EIGHT_SECONDS = 8_000L
        const val ANSWER = 500L
        const val LAPSE = 4_000L
        const val TWO_RINGS = 6_000L
        const val LENGTH = 52_000L
        const val TEN_MINUTES = 600_000L
    }
}
