package studio.ui.phone.lock

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.engine.session.Intent
import studio.ui.phone.glass.GlassWindow
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.settleShell
import studio.ui.phone.shell.homePill
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What a hand does in the last seconds without meaning to read on, and what must not come of it. */
@Suppress("MagicNumber") // Pixels, frames of 16 ms and seconds, written where they are read.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class LastTouchTest {
    private val pressed = mutableListOf<String>()
    private val focus = FocusRequester()
    private var open by mutableStateOf(false)
    private var viewer by mutableStateOf(false)

    /** From above: the way to the newest line, a page that takes keys, and the pill of the phone. */
    @Composable
    private fun page() {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .answersToTheLast { pressed.add("last") }
                    .clickable { pressed.add("click") },
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .focusRequester(focus)
                    .onKeyEvent { pressed.add("key") }
                    .focusable(),
            )
            homePill("Home", Color.White) { pressed.add("home") }
        }
        BackHandler { pressed.add("back") }
        if (open) {
            LocalGlass.current?.Covered {}
            BackHandler { pressed.add("picture") }
        }
        LocalGlass.current?.Tells()
        if (viewer) {
            GlassWindow({ viewer = false }) {
                Box(
                    Modifier.fillMaxSize().clickable {
                        pressed.add("close")
                        viewer = false
                    },
                )
            }
        }
    }

    /** Before the last seconds each of them answers, or a test here would say nothing. */
    private fun begun(view: ComposeView) {
        focus.requestFocus()
        view.key()
        view.back()
        view.stroke(50f, 50f)
        view.stroke(view.height - 24f, 300f)
        assertEquals(listOf("key", "key", "back", "click", "home"), pressed)
        pressed.clear()
    }

    @Test
    fun noKeyReachesThePage() =
        lastSeconds({ page() }, ::begun) { view, _ ->
            view.key()
            assertEquals(emptyList(), pressed)
        }

    /** He has looked into another app and is back. Every Back of the page has asked anew meanwhile. */
    @Test
    fun backReachesNothingAfterHeWasAway() =
        lastSeconds({ page() }, ::begun) { view, _ ->
            val life = (view.context as ComponentActivity).lifecycle as LifecycleRegistry
            life.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            life.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            view.settleShell()
            life.handleLifecycleEvent(Lifecycle.Event.ON_START)
            life.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            view.settleShell()
            view.back()
            assertEquals(emptyList(), pressed)
        }

    /** One press and it answers once. A stroke that begins on it only moves the page. */
    @Test
    fun theWayToTheLastLineAnswersOnce() =
        lastSeconds({ page() }, ::begun) { view, _ ->
            view.stroke(50f, 400f)
            assertEquals(emptyList(), pressed)
            view.stroke(50f, 50f)
            assertEquals(listOf("last"), pressed)
        }

    /** The one lifts, the other still lies there: he has not let go. */
    @Test
    fun aSecondFingerThatLiftsDoesNotEndTheReading() =
        lastSeconds({ page() }, ::begun) { view, time ->
            val down = SystemClock.uptimeMillis()
            view.fingers(MotionEvent.ACTION_DOWN, down, 300f)
            view.fingers(MotionEvent.ACTION_POINTER_DOWN or SECOND, down, 300f, 400f)
            view.fingers(MotionEvent.ACTION_POINTER_UP or SECOND, down, 300f, 400f)
            repeat(6) {
                view.settleShell(64)
                time.advance(1_000L)
                assertNull(time.director.state.value.director.ending)
            }
            view.fingers(MotionEvent.ACTION_UP, down, 300f)
        }

    /** A stroke from the edge upwards is how one scrolls, and how one leaves an app. In the last seconds it only scrolls. */
    @Test
    fun aStrokeOverThePillLeadsNowhere() =
        lastSeconds({ page() }, ::begun) { view, _ ->
            view.stroke(view.height - 24f, 300f)
            assertEquals(emptyList(), pressed)
        }

    /** He has read it and taps to go on, as he did all evening. The taps change nothing, so they must not hold him either. */
    @Test
    fun whoeverOnlyTapsIsNotKept() =
        lastSeconds({ page() }, ::begun) { view, time ->
            repeat(10) {
                view.stroke(300f, 300f)
                time.advance(1_000L)
            }
            assertNotNull(
                time.director.state.value.director.ending,
                "He taps for ten seconds and the evening does not end",
            )
        }

    /** He goes back to the last line because he wants to read it, so from there it has its whole time. */
    @Test
    fun theWayToTheLastLineGivesTimeToReadIt() =
        lastSeconds({ page() }, ::begun) { view, time ->
            time.advance(1_500L)
            view.stroke(50f, 50f)
            time.advance(1_900L)
            assertNull(time.director.state.value.director.ending)
        }

    /** A picture lies over the phone, and the last lines wait behind it. Its own Back is the way to them. */
    @Test
    fun whatLiesOverThePhoneHasItsBack() =
        lastSeconds({ page() }, {
            begun(it)
            open = true
        }) { view, _ ->
            view.back()
            assertEquals(listOf("picture"), pressed)
        }

    /** The app may rest at any time. Only in the last seconds a press gets nowhere then. */
    @Test
    fun whileTheAppRestsOnlyTheLastSecondsTakeThePresses() =
        lastSeconds({ page() }, ::begun, { view ->
            view.back()
            view.stroke(50f, 50f)
            assertEquals(listOf("back", "click"), pressed)
            pressed.clear()
        }) { view, time ->
            time.director.intent(Intent.Pause)
            time.advance(0L)
            view.settleShell()
            view.back()
            view.key()
            assertEquals(emptyList(), pressed)
        }

    /** A photo has a window of its own. A finger closes it as ever, however long he looks at it, and then he has his time. */
    @Test
    fun aFingerClosesThePictureAndTheLastLinesBeginAnew() =
        lastSeconds({ page() }, {
            begun(it)
            viewer = true
        }) { view, time ->
            time.advance(60_000L)
            assertNull(time.director.state.value.director.ending)
            val window = checkNotNull(ShadowDialog.getLatestDialog()?.window).decorView
            val down = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                window.dispatchTouchEvent(MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, 150f, 300f, 0))
                view.settleShell(1)
            }
            view.settleShell()
            assertEquals(listOf("close"), pressed)
            time.advance(1_900L)
            assertNull(time.director.state.value.director.ending)
            time.advance(200L)
            assertNotNull(time.director.state.value.director.ending)
        }
}
