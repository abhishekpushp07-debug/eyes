package studio.apps.calls

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.call.CallErrand
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** She asks for something that lies somewhere else in the phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LookAwayTest {
    private val sent = mutableListOf<TalkAct>()
    private val hand = TalkHand({}) { act, _ -> sent += act }
    private val time = TalkClock()
    private var talk by mutableStateOf(CallSample.speaks)

    /** Her question has the same clock and the same way out when the answer lies somewhere else in the phone. */
    @Test
    fun whoeverIsSentToLookSeesHisTimeAndMayLetItPass() {
        val asks = CallErrand("Where does it stop?", "TAPE") { }
        onPhone({ sampleTalk(talk, hand, time, errand = asks) }) {
            talk = CallSample.sends.copy(answerIn = CallSample.halfGone)
            advance(AWAKE_MS)
            assertTrue(reads(CLOCK))
            talk = CallSample.sends.copy(answerIn = CallTime(waits = CallSample.halfGone.runs))
            advance(AWAKE_MS)
            assertFalse(reads(CLOCK))
            repeat(TIMES) { push("Let it pass") }
            assertEquals(listOf<TalkAct>(TalkAct.LetPass), sent)
        }
    }

    /** The word of the tool stands on the button. A tool without one is looked at all the same. */
    @Test
    fun heIsSentToLookAsOftenAsHeLikesAndNoTapForHerLastLineSendsHim() {
        for ((word, button) in listOf("TAPE" to "TAPE", null to "Take a look")) {
            var gone = 0
            val asks = CallErrand("Where does it stop?", word) { gone++ }
            val fresh = TalkHand({}) { act, _ -> sent += act }
            onPhone({ sampleTalk(talk, fresh, time, errand = asks) }) {
                talk = CallSample.sends
                advance(NEXT_FRAMES_MS)
                assertTrue(assertNotNull(node(button).press)())
                assertEquals(NOTHING, gone, "That tap was for her last line")
                advance(AWAKE_MS)
                assertTrue(reads("Where does it stop?"))
                repeat(TIMES) { push(button) }
                push("End")
                tap(PICTURE_Y)
                assertEquals(TIMES, gone)
                assertEquals(emptyList(), sent)
            }
            talk = CallSample.speaks
        }
    }

    private fun CallPhone.reads(line: String) = nodes().any { it.words == line }

    private companion object {
        const val AWAKE_MS = 640L
        const val NEXT_FRAMES_MS = 48L
        const val NOTHING = 0
        const val CLOCK = "There is a clock here"
        const val TIMES = 3
        const val PICTURE_Y = 330f
    }
}
