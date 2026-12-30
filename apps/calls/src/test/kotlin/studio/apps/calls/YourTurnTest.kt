package studio.apps.calls

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.phone.call.CallErrand
import kotlin.test.assertEquals

/** What a player hears who does not see that she has stopped and waits for him. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class YourTurnTest {
    private val manager = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
    private val hand = TalkHand({}) { _, _ -> }
    private val time = TalkClock()
    private var talk by mutableStateOf(CallSample.speaks)

    @Before
    fun somebodyListens() {
        val reader = AccessibilityServiceInfo().apply { feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN }
        shadowOf(manager).apply {
            setEnabledAccessibilityServiceList(listOf(reader))
            setEnabled(true)
            setTouchExplorationEnabled(true)
        }
    }

    @Test
    fun aReaderSaysOnceAndPolitelyThatItIsHisTurnAndForWhat() {
        val one = CallSample.asks.turn as Turn.Choose
        val turns =
            mapOf(
                CallSample.sends to "Where does it stop?",
                CallSample.asks to "Your turn. 2 answers",
                CallSample.asks.copy(turn = one.copy(options = one.options.takeLast(ONE))) to
                    "Your turn. ${CallSample.ONE}",
                CallSample.wants to "Your turn. What will you describe?",
                CallSample.waits to "Your turn. On the porch. My key is inside.",
            )
        onPhone({ sampleTalk(talk, hand, time, errand = CallErrand("Where does it stop?", "TAPE") { }) }) {
            for ((asked, words) in turns) {
                talk = CallSample.speaks
                advance(A_WHILE_MS)
                val before = events().size
                talk = asked
                advance(A_WHILE_MS)
                assertEquals(listOf(words), said(before))
                assertEquals(listOf(words), waiting())
                advance(HE_THINKS_MS)
                val waits = "Ravi, Waits for you"
                assertEquals(listOf(words, waits), said(before), "Once each, while he thinks")
            }
        }
    }

    /** The regions that speak by themselves and belong to his turn: her last line is one too. */
    private fun CallPhone.waiting() =
        nodes()
            .filter { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite }
            .map { it.spoken.ifEmpty { it.words } }
            .minus(CallSample.lines.last().text)

    /** What has been said since. The clock of the call is told to the reader too, but no such region: he does not say it. */
    private fun CallPhone.said(since: Int) = events().drop(since).filter { it in waiting() }

    /** Every new word of a place, as the phone hands it to its reader. */
    private fun events(): List<String> =
        shadowOf(manager)
            .sentAccessibilityEvents
            .filter { it.contentChangeTypes and AccessibilityEvent.CONTENT_CHANGE_TYPE_CONTENT_DESCRIPTION != NOTHING }
            .mapNotNull { it.contentDescription?.toString() }

    private companion object {
        const val A_WHILE_MS = 640L
        const val HE_THINKS_MS = 10_000L
        const val NOTHING = 0
        const val ONE = 1
    }
}
