package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.notify.AlertLabel
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.BannerWindow
import studio.ui.phone.notify.NoticeAction
import studio.ui.phone.notify.NoticeLabels
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotifyA11y
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.noticeWindow
import studio.ui.phone.notify.sessionAlerts
import studio.ui.phone.notify.sessionLock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private typealias NoticeTime = VirtualDirector<TitleSession, SessionState>

@Suppress("MagicNumber") // Synthetic wall-clock offsets, story minutes and timeout boundaries.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NoticeWindowTest {
    private val pair =
        listOf(
            Op.Enter(chat),
            Op.Say(sender, Body.Text("First"), StoryInstant(360L)),
            Op.Enter(group),
            Op.Say(sender, Body.Text("Second"), StoryInstant(361L)),
        )
    private val labels = NotifyA11y(NoticeLabels("open", "dismiss") { "New from $it" })
    private val sample = lockStyle(false)
    private val lockCard =
        NoticeStyle<NoticeTarget>(sample.card.palette, {}, { labels.lock(it, NoticeAction.OPEN_CHAT) })
    private val style = LockStyle(lockCard, sample.heading, sample.insertionMs, sample.wallpaper)
    private val card = NoticeStyle<NoticeTarget>(sample.card.palette, {}, labels::banner)
    private val leading = AlertLabel("New", labels::pill)

    @Composable
    private fun phone(
        notices: SessionNotices,
        session: TitleSession,
    ) {
        Box {
            sessionAlerts(notices, card, BannerMotion(0, true), leading, open = { session.intent(Intent.Focus(it)) })
            sessionLock(notices, style, "Earlier", { session.intent(Intent.Focus(it)) }) { error("Unexpected home") }
        }
    }

    private fun open(
        time: NoticeTime,
        notices: SessionNotices,
    ) {
        val timeout = time.nowMs + 10_000L
        while (notices.state.value.center.lockStack
                .isEmpty() && time.nowMs < timeout
        ) {
            time.advance(10L)
        }
        val first = notices.state.value
        notices.tap(first.playback, NoticeTarget.Open(chat)) {}
        time.advanceUntilIdle()
    }

    @Test
    fun aFocusedBannerKeepsItsPoliteLabelUntilFocusLeavesThenOnlyThePillRemains() {
        NoticePlayback(pair, follow = true).use { fixture ->
            fixture.session().use { time ->
                val program = NoticeProgram(pair, true)
                val notices = SessionNotices(time.director, program.title, time.clock, time.scope)
                time.advance(with(program.title.manifest.pacing) { bubbleGapMs + minTypingMs })
                withShell({ phone(notices, time.director) }) { view ->
                    val first =
                        notices.state.value.center.lockStack
                            .single()
                            .newest
                    val node =
                        view.shellNodes().single {
                            it.noticeDescription() ==
                                labels.lock(first, NoticeAction.OPEN_CHAT)
                        }
                    assertEquals(Role.Button, node.config[SemanticsProperties.Role])
                    assertTrue(node.config[SemanticsActions.OnClick].action?.invoke() == true)
                    verifyFocus(view, time, notices)
                }
            }
        }
    }

    @Test
    fun retainedBannerRejectsPressDuringActivityPause() = checkActivityPause(resumeFirst = false)

    @Test
    fun retainedBannerRejectsPressAfterImmediateActivityResume() = checkActivityPause(resumeFirst = true)

    private fun checkActivityPause(resumeFirst: Boolean) {
        val program = NoticeProgram(pair, follow = true)
        program.session().use { time ->
            val session = time.director
            val notices = SessionNotices(session, program.title, time.clock, time.scope)
            time.advanceUntilIdle()
            notices.tap(notices.state.value.playback, NoticeTarget.Open(chat)) {}
            awaitBanner(time, notices)
            val banner = assertNotNull(notices.state.value.center.banner)
            val routes = mutableListOf<Ctx>()
            withShellActivity({
                noticeWindow(notices, openingApp = false)
                sessionAlerts(notices, card, BannerMotion(0, true), leading) {
                    routes.add(it)
                    session.intent(Intent.Focus(it))
                }
            }) { activity, view ->
                val alert = view.shellNodes().single { it.noticeDescription() == labels.banner(banner) }
                val retained = assertNotNull(alert.config[SemanticsActions.OnClick].action)
                activity.pause()
                if (resumeFirst) activity.resume()
                assertFalse(retained())
                assertTrue(routes.isEmpty())
                if (!resumeFirst) activity.resume()
                view.settleShell()
                time.advance(0L)
                view.settleShell()
                assertEquals(chat, session.state.value.director.focus)
                assertFalse(retained())
                val fresh = view.shellNodes().single { it.noticeDescription() == labels.banner(banner) }
                assertTrue(fresh.config[SemanticsActions.OnClick].action?.invoke() == true)
                time.advance(0L)
                assertEquals(listOf<Ctx>(group), routes)
                assertEquals(group, session.state.value.director.focus)
            }
        }
    }

    private fun awaitBanner(
        time: NoticeTime,
        notices: SessionNotices,
    ) {
        val end = time.nowMs + 10_000L
        while (notices.state.value.center.banner == null && time.nowMs < end) time.advance(10L)
    }

    private fun verifyFocus(
        view: ComposeView,
        time: NoticeTime,
        notices: SessionNotices,
    ) {
        awaitBanner(time, notices)
        val current = notices.state.value
        val banner = assertNotNull(current.center.banner)
        notices.window(current.playback, BannerWindow(accessibilityFocus = banner.seq), false)
        time.advance(10_000L)
        view.settleShell()
        val node = view.shellNodes().single { it.noticeDescription() == labels.banner(banner) }
        assertEquals(Role.Button, node.config[SemanticsProperties.Role])
        assertEquals(LiveRegionMode.Polite, node.config[SemanticsProperties.LiveRegion])
        notices.window(current.playback, BannerWindow(), false)
        time.advance(0L)
        view.settleShell()
        val pill = view.shellNodes().single { it.noticeDescription() == labels.pill(banner) }
        assertEquals(Role.Button, pill.config[SemanticsProperties.Role])
        assertNull(pill.config.getOrNull(SemanticsProperties.LiveRegion))
        assertNull(notices.state.value.center.banner)
        assertEquals(current.shade, notices.state.value.shade)
    }

    @Test
    fun theOneHourAndSevenHourReturnsPreserveThePriorRouteAndMarks() {
        NoticePlayback(pair + pair, follow = true).use { fixture ->
            fixture.session().use { time ->
                val session = time.director
                val notices = SessionNotices(session, NoticeProgram(pair + pair, true).title, time.clock, time.scope)
                open(time, notices)
                for (focus in listOf(group, chat)) {
                    session.intent(Intent.Focus(focus))
                    time.advanceUntilIdle()
                }
                session.intent(Intent.View(chat.id, 3, session.state.value.playback))
                time.advanceUntilIdle()
                val previous = session.state.value
                assertEquals(3, previous.readThrough[chat.id])
                withShell({ phone(notices, session) }) { view ->
                    for (hours in listOf(1L, 6L, 7L)) {
                        session.intent(Intent.Pause)
                        time.advance(0L)
                        time.advance(hours * 3_600_000L)
                        session.intent(Intent.Resume)
                        time.advanceUntilIdle()
                        view.settleShell()
                        verifyRecap(view, notices, hours)
                        time.advance(0L)
                        view.settleShell()
                        assertNull(notices.state.value.recap)
                        assertEquals(previous.readThrough, session.state.value.readThrough)
                        assertEquals(previous.director.focus, session.state.value.director.focus)
                        assertEquals(previous.view.revealed, session.state.value.view.revealed)
                    }
                }
            }
        }
    }

    private fun verifyRecap(
        view: ComposeView,
        notices: SessionNotices,
        hours: Long,
    ) {
        val rows = view.shellNodes().filter { it.noticeDescription() != null }
        val old = rows.filter { it.noticeDescription()?.contains("Earlier") == true }
        if (hours <= 6L) {
            assertNull(notices.state.value.recap)
            assertTrue(old.isEmpty())
        } else {
            assertEquals(4, rows.size)
            assertEquals(3, old.size)
            assertTrue(
                rows
                    .first()
                    .config[SemanticsActions.OnClick]
                    .action
                    ?.invoke() == true,
            )
        }
    }
}
