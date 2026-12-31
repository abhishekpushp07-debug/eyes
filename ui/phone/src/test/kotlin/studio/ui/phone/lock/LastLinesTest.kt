package studio.ui.phone.lock

import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.PacingProfile
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback
import studio.ui.phone.lockStyle
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.settleShell
import studio.ui.phone.shell.PhoneSession
import studio.ui.phone.shellNodes
import studio.ui.phone.shellText
import studio.ui.phone.withShell
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The evening is over, and its last lines are still to be read. */
@Suppress("MagicNumber") // Rows, pixels and frames of 16 ms, written where they are read.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class LastLinesTest {
    private val script =
        listOf(Op.Enter(NoticePlayback.chat)) +
            listOf("Before", "Last").map { Op.Say(NoticePlayback.sender, Body.Text(it)) }
    private val list = LazyListState()
    private val pressed = mutableListOf<String>()
    private var late by mutableStateOf(false)

    @Composable
    private fun page(session: TitleSession) {
        val rows by session.state.map { it.view.revealed }.collectAsStateWithLifecycle(NONE)
        LazyColumn(Modifier.fillMaxSize(), list) {
            item { BasicText("Told $rows") }
            items(40) { row ->
                BasicText("Row $row", Modifier.fillMaxWidth().height(48.dp).clickable { pressed.add("row") })
            }
        }
        if (late) BackHandler { pressed.add("back") }
    }

    private fun atTheEnd(check: (ComposeView, VirtualDirector<TitleSession, SessionState>) -> Unit) =
        NoticePlayback(script, ending = true).use { fixture ->
            fixture.session().use { time ->
                val session = time.director
                time.advance(PacingProfile().run { bubbleGapMs + minTypingMs })
                val sample = lockStyle(false)
                val card = NoticeStyle<Unit>(sample.card.palette, {}, { it.preview })
                val style = LockStyle(card, sample.heading, sample.insertionMs, sample.wallpaper)
                val ending = EndingPresentation(style, "Phone", "Continue", SleepWake(true))
                withShell({ sessionEnding(PhoneSession(session), ending, {}, {}) { page(session) } }) { view ->
                    session.intent(
                        Intent.Unlock(
                            session.state.value.director.notices
                                .single(),
                        ),
                    )
                    time.advance(NONE.toLong())
                    late = true
                    view.settleShell()
                    val limit = time.nowMs + 10_000L
                    while (!session.state.value.view.ended && time.nowMs < limit) time.advance(10L)
                    assertTrue(session.state.value.let { it.view.ended && it.director.ending == null })
                    view.settleShell(10)
                    check(view, time)
                }
            }
        }

    @Test
    fun theLastRowArrivesAndIsHeard() =
        atTheEnd { view, time ->
            assertEquals("Told ${time.director.state.value.view.revealed}", view.shellText().firstOrNull())
            assertTrue(view.shellNodes().any { SemanticsProperties.VerticalScrollAxisRange in it.config })
        }

    @Test
    fun aFingerMovesTheList() =
        atTheEnd { view, _ ->
            view.stroke(700f, 300f)
            assertTrue(list.firstVisibleItemIndex > 3, "the list stands at ${list.firstVisibleItemIndex}")
        }

    @Test
    fun aPressALongPressAndBackReachNothing() =
        atTheEnd { view, _ ->
            view.stroke(300f, 300f)
            view.stroke(300f, 300f, frames = 60)
            (view.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            view.settleShell()
            assertEquals(emptyList(), pressed)
        }

    /** Two seconds, and he has not let go: the evening waits, and ends when he has had his time without a finger on it. */
    @Test
    fun theEveningDoesNotEndUnderAFinger() =
        atTheEnd { view, time ->
            val down = SystemClock.uptimeMillis()
            view.finger(MotionEvent.ACTION_DOWN, down, 300f)
            repeat(4) {
                view.settleShell(64)
                time.advance(1_000L)
                assertNull(time.director.state.value.director.ending)
            }
            view.finger(MotionEvent.ACTION_UP, down, 300f)
            time.advance(1_900L)
            assertNull(time.director.state.value.director.ending)
            time.advance(200L)
            assertNotNull(time.director.state.value.director.ending)
        }

    /** A voice needs longer than eyes. */
    @Test
    fun whoeverHearsItHasTwiceTheTime() {
        val manager =
            checkNotNull(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java))
        shadowOf(manager).setTouchExplorationEnabled(true)
        atTheEnd { _, time ->
            time.advance(3_500L)
            assertNull(time.director.state.value.director.ending)
            time.advance(1_000L)
            assertNotNull(time.director.state.value.director.ending)
        }
    }

    /** One finger from one height to another. Where both are the same it is a press, and a long one after many [frames]. */
    private fun ComposeView.stroke(
        from: Float,
        to: Float,
        frames: Int = 1,
    ) {
        val down = SystemClock.uptimeMillis()
        finger(MotionEvent.ACTION_DOWN, down, from)
        settleShell(frames)
        if (from != to) for (step in 1..8) finger(MotionEvent.ACTION_MOVE, down, from + (to - from) * step / 8)
        finger(MotionEvent.ACTION_UP, down, to)
        settleShell(20)
    }

    private fun ComposeView.finger(
        action: Int,
        down: Long,
        y: Float,
    ) {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, 200f, y, 0)
        dispatchTouchEvent(event)
        event.recycle()
        settleShell(1)
    }

    private companion object {
        const val NONE = 0
    }
}
