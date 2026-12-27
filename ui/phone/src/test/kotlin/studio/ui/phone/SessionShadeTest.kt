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
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.notify.AlertLabel
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.ShadePresentation
import studio.ui.phone.notify.reminderLabel
import studio.ui.phone.notify.sessionAlerts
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
    private val lock = LockStyle(card, sample.heading, sample.insertionMs, sample.wallpaper)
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
                time.advanceUntilIdle()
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

    @Test
    fun retainedLockNoticeRejectsPressAfterImmediateActivityResume() {
        program.session().use { time ->
            val session = time.director
            val notices = SessionNotices(session, program.title, time.clock, time.scope)
            val routes = mutableListOf<Ctx>()
            val open: (Ctx) -> Unit = {
                routes.add(it)
                session.intent(Intent.Focus(it))
            }
            time.advanceUntilIdle()
            withShellActivity({ lockedShade(notices, open) }) { activity, view ->
                assertTrue(session.state.value.director.locked)
                val held = view.waitingAction("Arrival")
                activity.pause().resume()
                assertFalse(held())
                time.advance(0L)
                view.settleShell()
                assertFalse(held())
                time.advance(0L)
                assertTrue(routes.isEmpty())
                assertTrue(session.state.value.director.locked)
                assertFalse("Date" in view.shellText())
                assertTrue(view.waitingAction("Arrival").invoke())
                time.advanceUntilIdle()
                assertEquals(listOf<Ctx>(chat), routes)
                assertEquals(chat, session.state.value.director.focus)
                assertFalse(session.state.value.director.locked)
            }
        }
    }

    @Test
    fun onlyTheFreshPillCanRouteAfterAnImmediateResume() = checkResume(inShade = false)

    @Test
    fun onlyTheFreshShadeRowCanRouteAfterAnImmediateResume() = checkResume(inShade = true)

    private fun checkResume(inShade: Boolean) {
        val messages = script + Op.Enter(group) + Op.Say(sender, Body.Text("Waiting"), StoryInstant(361L))
        val inbox = NoticeProgram(messages, follow = true)
        inbox.session().use { time ->
            val notices = SessionNotices(time.director, inbox.title, time.clock, time.scope)
            time.advanceUntilIdle()
            notices.tap(notices.state.value.playback, NoticeTarget.Open(chat)) {}
            time.advanceUntilIdle()
            val waiting = checkNotNull(notices.state.value.leading.pill)
            assertEquals(NoticeTarget.Open(group), waiting.context)
            val pill = AlertLabel("New", { "Pending ${it.preview}" })
            val description = if (inShade) waiting.preview else pill.description(waiting)
            val routes = mutableListOf<Ctx>()
            val open: (Ctx) -> Unit = { routes.add(it) }
            withShellActivity({
                val pull = rememberShadePull { snap() }
                sessionShade(notices, pull, shade, open) {
                    Column {
                        statusBar(clock, profile, TextStyle.Default, pull.handle) {}
                        sessionAlerts(notices, card, BannerMotion(0, true), pill, open)
                    }
                }
            }) { activity, view ->
                if (inShade) view.expand()
                val retained = view.waitingAction(description)
                activity.pause()
                assertFalse(retained())
                activity.resume()
                assertFalse(retained())
                view.settleShell()
                assertFalse(retained())
                assertEquals(inShade, "Date" in view.shellText())
                assertTrue(routes.isEmpty())
                assertTrue(view.waitingAction(description).invoke())
                assertEquals(listOf<Ctx>(group), routes)
            }
        }
    }

    private fun ComposeView.waitingAction(description: String): () -> Boolean {
        val row = shellNodes().single { it.noticeDescription() == description }
        return checkNotNull(row.config[SemanticsActions.OnClick].action)
    }

    @Test
    fun remindersDismissFromTheBannerAndFromTheShadeAboveALockedPhone() {
        checkReminder(locked = false)
        checkReminder(locked = true)
    }

    private fun checkReminder(locked: Boolean) {
        val alarm = Op.Sys(SysEvent("reminder", mapOf("label" to "Break")), StoryInstant(1260L))
        val pause = if (locked) listOf(Op.Lock("Paused", false)) else emptyList()
        NoticePlayback(script + alarm + pause, follow = true).use { fixture ->
            fixture.session().use { time ->
                val session = time.director
                val notices = SessionNotices(session, program.title, time.clock, time.scope)
                time.advanceUntilIdle()
                notices.tap(notices.state.value.playback, NoticeTarget.Open(chat)) {}
                val limit = time.nowMs + 10_000L
                while (time.nowMs < limit && !notices.showing(locked)) time.advance(10L)
                withShell({ reminderPhone(notices, locked) }) { view ->
                    val row =
                        notices.state.value.shade
                            .single()
                            .single()
                    assertEquals("“Break”", row.sender)
                    assertEquals("21:00", row.preview)
                    assertEquals(listOf("21:00"), view.shellNodes().mapNotNull { it.noticeDescription() })
                    if (locked) view.expand()
                    val visible = view.shellNodes().single { it.noticeDescription() == "21:00" }
                    assertTrue(visible.config[SemanticsActions.OnClick].action?.invoke() == true)
                    time.advance(0L)
                    view.settleShell()
                    assertTrue(
                        notices.state.value.shade
                            .isEmpty(),
                    )
                    assertEquals(locked, session.state.value.director.locked)
                    val record =
                        session.state.value.view
                            .items(chat)
                            .filterIsInstance<Item.Pill>()
                            .single()
                    assertEquals("“Break” · 21:00", record.reminderLabel(chat.id))
                }
            }
        }
    }

    private fun SessionNotices.showing(locked: Boolean): Boolean =
        if (locked) state.value.lock != null else state.value.center.banner != null

    @Composable
    private fun reminderPhone(
        notices: SessionNotices,
        locked: Boolean,
    ) {
        if (locked) {
            lockedShade(notices) { error("A reminder cannot open a chat") }
        } else {
            sessionAlerts(notices, card, BannerMotion(0, true), "New") { error("A reminder cannot open a chat") }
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
