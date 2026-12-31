package studio.engine

import studio.engine.CallStory.Companion.atHome
import studio.engine.CallStory.Companion.ended
import studio.engine.CallStory.Companion.event
import studio.engine.CallStory.Companion.maa
import studio.engine.CallStory.Companion.onTheLine
import studio.engine.CallStory.Companion.ravi
import studio.engine.CallStory.Companion.says
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals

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
        const val TEN_MINUTES = 600_000L
        const val END_S = 20.0
    }
}
