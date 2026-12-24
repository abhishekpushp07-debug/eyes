package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.world.Ctx
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.ShadePresentation
import studio.ui.phone.notify.sessionLock
import studio.ui.phone.notify.sessionShade
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.rememberShadePull
import studio.ui.phone.shell.statusBar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic clock and physical drag at mdpi.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class SessionShadeTest {
    private val clock = mutableStateOf(StoryInstant(360L))
    private val profile = StatusProfile("", 75, clock.value)
    private val script = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Arrival"), clock.value))
    private val program = NoticeProgram(script, follow = true)
    private val sample = lockStyle(false)
    private val card = NoticeStyle<NoticeTarget>(sample.card.palette, {}, { it.preview })
    private val lock = LockStyle(card, sample.clock, sample.date, sample.insertionMs, sample.wallpaper)
    private val shade = ShadePresentation("Date", "Empty", Color.White, TextStyle.Default, card)

    @Test
    fun pullingFromTheLockUsesTheSameNoticeAndRoutesOnlyOnce() {
        NoticePlayback(script, follow = true).use { fixture ->
            fixture.session().use { time ->
                val session = time.director
                val notices = SessionNotices(session, program.title, time.clock, time.scope)
                val routes = mutableListOf<Ctx>()
                val open: (Ctx) -> Unit = {
                    routes.add(it)
                    session.intent(Intent.Focus(it))
                }
                time.advance(program.title.manifest.pacing.bubbleGapMs)
                withShell({ lockedShade(notices, open) }) { view ->
                    val before = view.shellNodes().mapNotNull { it.noticeDescription() }
                    assertEquals(listOf("Arrival"), before)
                    val lockRow = view.shellNodes().single { it.noticeDescription() == "Arrival" }
                    val retained = checkNotNull(lockRow.config[SemanticsActions.OnClick].action)
                    view.expand {
                        assertFalse(retained())
                        assertTrue(routes.isEmpty())
                        assertTrue(session.state.value.director.locked)
                    }
                    assertEquals(before, view.shellNodes().mapNotNull { it.noticeDescription() })
                    val row = view.shellNodes().single { it.noticeDescription() == "Arrival" }
                    val tap = checkNotNull(row.config[SemanticsActions.OnClick].action)
                    assertTrue(tap())
                    assertFalse(tap())
                    time.advanceUntilIdle()
                    view.settleShell()
                    assertEquals(listOf<Ctx>(chat), routes)
                    assertEquals(chat, session.state.value.director.focus)
                    assertFalse(session.state.value.director.locked)
                    assertFalse("Date" in view.shellText())
                    view.expand()
                    assertTrue("Empty" in view.shellText())
                }
            }
        }
    }

    @Composable
    private fun lockedShade(
        notices: SessionNotices,
        open: (Ctx) -> Unit,
    ) {
        val pull = rememberShadePull { snap() }
        sessionShade(notices, pull, shade, open) {
            Column {
                statusBar(clock, profile, TextStyle.Default, pull.handle) {}
                sessionLock(notices, lock, "Earlier", open) { error("Unexpected Home") }
            }
        }
    }

    private fun ComposeView.expand(whileCovered: () -> Unit = {}) {
        val start = SystemClock.uptimeMillis()
        for ((action, y) in listOf(
            MotionEvent.ACTION_DOWN to 8f,
            MotionEvent.ACTION_MOVE to 670f,
            MotionEvent.ACTION_UP to 670f,
        )) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, width / 2f, y, 0)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
            settleShell()
            if (action != MotionEvent.ACTION_DOWN) whileCovered()
        }
        settleShell()
        assertTrue("Date" in shellText())
    }
}
