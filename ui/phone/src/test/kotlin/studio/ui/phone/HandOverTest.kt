package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextStyle
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryInstant
import studio.ui.phone.phone.HandOver
import studio.ui.phone.phone.HandOverMoment
import studio.ui.phone.phone.HandOverPlay
import studio.ui.phone.phone.PhoneTurn
import studio.ui.phone.shell.PhoneLook
import kotlin.test.assertEquals
import kotlin.test.assertFalse

// Places on the timeline, minutes and frame counts are samples.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HandOverTest {
    private val old = PhoneTurn(0, PhoneLook(Color.Blue), StoryInstant(LATE))
    private val other = PhoneTurn(4, PhoneLook(Color.Red), StoryInstant(EARLY))
    private val play = HandOverPlay(old)
    private var taps = 0
    private var backs = 0

    @Test
    fun neitherBackNorATouchReachesAPhoneThatIsNotInTheHand() {
        withShell({ HandOver(play, TextStyle()) { page() } }) { view ->
            view.expect(reached = true)
            play.follow(other, reduced = false) { "" }
            view.settleShell(ONE_FRAME)
            for (moment in HandOverMoment.entries) {
                while (play.state.moment < moment) view.settleShell(ONE_FRAME)
                view.expect(reached = moment == HandOverMoment.HELD)
                assertEquals(other, play.state.turn)
            }
        }
    }

    @Test
    fun withReducedMotionTheOtherPhoneIsThereAtOnce() {
        withShell({ HandOver(play, TextStyle()) { page() } }) { view ->
            play.follow(other, reduced = true) { "" }
            assertFalse(play.moving)
            view.settleShell(ONE_FRAME)
            view.expect(reached = true)
        }
    }

    /** Its way back is registered anew at every moment, so it is always the newest one and would be asked first. */
    @Composable
    private fun page() {
        key(play.state.moment) { BackHandler { backs++ } }
        Box(Modifier.fillMaxSize().clickable { taps++ }) { BasicText("Page") }
    }

    private fun ComposeView.expect(reached: Boolean) {
        val once = if (reached) 1 else 0
        taps = 0
        backs = 0
        assertEquals(once, shellNodes().count { SemanticsActions.OnClick in it.config }, "read aloud")
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, MIDDLE, MIDDLE, 0)
            dispatchTouchEvent(event)
            event.recycle()
        }
        (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
        assertEquals(once to once, taps to backs, "taps and backs at ${play.state.moment}")
        assertFalse((context as ComponentActivity).isFinishing)
    }

    private companion object {
        const val ONE_FRAME = 1
        const val MIDDLE = 200f
        const val LATE = 20_000L * 1_440L + 600L
        const val EARLY = LATE - 60L
    }
}
