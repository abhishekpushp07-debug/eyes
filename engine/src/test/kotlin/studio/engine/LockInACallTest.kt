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
import kotlin.test.assertIs

/** She is on the line, and his screen goes dark with a message on it. Both are still there when he looks again. */
internal class LockInACallTest {
    /** Her second sentence lasts four seconds. With a single word she would have hung up before anybody can look. */
    private val story: CallStory by lazy {
        val more = ravi.says("Two words more, and then I let you sleep, I promise")
        val call = listOf(event("incoming"), onTheLine, ravi.says("One"), Op.Lock("Maa: Awake?", false), more)
        val rows = listOf(atHome, says("Tonight.", "21:00")) + call + ended() + atHome + says("Dinner?", "21:20")
        CallStory(rows, direction = mapOf("stage.1" to ClockStory.stretch("21:20", END_S)))
    }

    /** Nothing goes on behind a lock screen, so the evening stands as well, also when somebody is on the line. */
    @Test
    fun theEveningStandsBehindTheLockScreenOfACall() {
        locked().use { v ->
            val left = v.screen.span?.remainingMs
            v.pass(TEN_MINUTES)
            v.now { unlock() }
            assertEquals(left, v.screen.span?.remainingMs)
        }
    }

    /** She has said a word already. When the phone has died on its lock screen she is still on the line. */
    @Test
    fun whoeverWasOnTheLineIsNotRungAgain() {
        val (point, step) = locked().use { v -> v.loop.snapshot() to v.step }
        CallLoop(story, point, step, locked = true).use { v ->
            assertIs<CallState.Connected>(v.call)
            v.now { unlock() }
            v.pass(TWO_SECONDS)
            assertIs<CallState.Connected>(v.call)
        }
    }

    /** From the unlock to the last row the same call is on the screen as on a phone that has not died. */
    @Test
    fun theRestOfTheCallIsTheSameOnAPhoneThatHasDied() {
        val alive = locked()
        val again = CallLoop(story, alive.loop.snapshot(), alive.step, locked = true)
        val (before, after) =
            listOf(alive, again).map { v ->
                v.use {
                    val seen = mutableListOf(v.call::class)
                    v.now { unlock() }
                    v.until { seen.add(v.call::class) && mode == DirectorMode.ENDED }
                    seen.zipWithNext().filter { (one, next) -> one != next }
                }
            }
        assertEquals(before, after)
        val ends =
            listOf(
                CallState.Connected::class to CallState.Ended::class,
                CallState.Ended::class to CallState.Idle::class,
            )
        assertEquals<List<Any>>(ends, after)
    }

    /** The lock screen after a dead phone is the one that he left: with a call behind it, or with none. */
    @Test
    fun aDeadPhoneShowsTheSameCallBehindItsLockScreen() {
        val lock = Op.Lock("Maa: Awake?", false)
        val rang = listOf(atHome, event("incoming"))
        val spoken = rang + onTheLine + ravi.says("One")
        for (before in listOf(rang, spoken, spoken + ended())) {
            val night = CallStory(before + lock + atHome + maa.says("Dinner?"))
            val (point, step, shown) =
                CallLoop(night).use { v ->
                    v.until {
                        if (mode == DirectorMode.WAITING_FOCUS) v.answer()
                        lockText != null
                    }
                    Triple(v.loop.snapshot(), v.step, v.call)
                }
            assertEquals(before == spoken, shown is CallState.Connected)
            CallLoop(night, point, step, locked = true).use { v ->
                assertEquals(shown::class, v.call::class, "After ${before.size} instructions")
                v.now { unlock() }
                assertEquals(shown::class, v.call::class, "Unlocked, after ${before.size} instructions")
                v.finish()
            }
        }
    }

    /** He has taken the call, and he is asked before anybody speaks. When the phone has died it does not ring again. */
    @Test
    fun whoeverIsAskedFirstOnTheLineIsNotRungAgain() {
        val rows = listOf(atHome, event("incoming"), onTheLine, Op.Ask(ASKED), ravi.says("Good"), ended())
        val night = CallStory(rows, listOf(option("Hello", "HELLO"), option("Not now", "SILENT")))
        for (seen in listOf(emptyList(), listOf(CallLoop.line), listOf(CallLoop.line, CallLoop.home))) {
            val taken = seen.isNotEmpty()
            val (point, step) =
                CallLoop(night).use { v ->
                    v.until { call is CallState.Ringing && mode == DirectorMode.IDLE }
                    seen.forEach { v.now { focus(it) } }
                    v.loop.snapshot() to v.step
                }
            CallLoop(night, point, step).use { v ->
                assertEquals(taken, v.call is CallState.Connected)
                if (!taken) assertIs<CallState.Ringing>(v.call)
            }
        }
    }

    private fun locked(): CallLoop =
        CallLoop(story).also { v ->
            v.untilRinging()
            v.answer()
            v.until { lockText != null }
        }

    private fun says(
        text: String,
        at: String,
    ): Op = Op.Say(maa.id, Body.Text(text), ClockStory.clock(at))

    private companion object {
        const val ASKED = 0
        const val TWO_SECONDS = 2_000L
        const val TEN_MINUTES = 600_000L
        const val END_S = 20.0
    }
}
