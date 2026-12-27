package studio.ui.phone

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.testkit.VirtualDirector
import studio.ui.kit.Studio
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.noticeWindow
import studio.ui.phone.notify.sessionAlertContents
import studio.ui.phone.notify.sessionShade
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.ShadePull
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.pageLayout
import studio.ui.phone.shell.phonePage
import studio.ui.phone.shell.rememberShadePull
import studio.ui.phone.shell.reportPhoneHeader
import studio.ui.phone.shell.statusBar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class ShadeBannerFocusTest {
    private lateinit var pull: ShadePull
    private val clock = mutableStateOf(StoryInstant(360L))
    private val profile = StatusProfile("Carrier", 90, clock.value)
    private val home = PhoneUiState<AppRoute>(locked = false)
    private val inbox = PhoneReducer.reduce(home, PhoneAction.OpenApp(app, AppRoute(app)))
    private val script =
        NoticeProgram(
            listOf(
                Op.Enter(chat),
                Op.Say(sender, Body.Text("First"), clock.value),
                Op.Enter(group),
                Op.Say(sender, Body.Text("Second"), StoryInstant(361L)),
            ),
            follow = true,
        )

    @Test
    fun coveringTheBannerReleasesBothHoldsWithoutChangingItsDeadline() = cover(closeEarly = false)

    @Test
    fun closingTheShadeBeforeExpiryRestoresOnlyTheNewButton() = cover(closeEarly = true)

    @Test
    fun virtualBannerRejectsClickAndDismissAfterImmediateActivityResume() {
        script.session().use { time ->
            val notices = groupBanner(time)
            val routes = mutableListOf<Ctx>()
            withShellActivity({ phone(notices) { routes.add(it) } }) { activity, view ->
                val old = Button(view)
                activity.pause().resume()
                assertFalse(old.perform(AccessibilityNodeInfo.ACTION_CLICK))
                assertFalse(old.perform(AccessibilityNodeInfo.ACTION_DISMISS))
                assertTrue(routes.isEmpty())
                view.settleShell()
                time.advance(0L)
                view.settleShell()
                old.assertInactive()
                Button(view).clickOnce()
                time.advance(0L)
                assertEquals(listOf<Ctx>(group), routes)
            }
        }
    }

    private fun groupBanner(time: VirtualDirector<TitleSession, SessionState>): SessionNotices {
        enableBannerScreenReader()
        val notices = SessionNotices(time.director, script.title, time.clock, time.scope)
        time.advanceUntilIdle()
        notices.tap(notices.state.value.playback, NoticeTarget.Open(chat)) {}
        val limit = time.nowMs + 10_000L
        while (notices.state.value.center.banner == null && time.nowMs < limit) time.advance(10L)
        return notices
    }

    private fun cover(closeEarly: Boolean) {
        script.session().use { time ->
            val notices = groupBanner(time)
            val banner = assertNotNull(notices.state.value.center.banner)
            val deadline = notices.state.value.center.queue.shownAtMs + 4_000L
            val shade = notices.state.value.shade
            val routes = mutableListOf<Ctx>()
            withShell({ phone(notices) { routes.add(it) } }) { view ->
                val old = Button(view)
                old.focus()
                time.advance(500L)
                view.settleShell()
                old.assertFocused()
                openShade(view)
                old.assertInactive()
                time.advance(0L)
                assertEquals(banner, notices.state.value.center.banner)
                assertTrue(routes.isEmpty())
                if (closeEarly) {
                    reopen(view, old)
                    time.advance(0L)
                    assertEquals(listOf<Ctx>(group), routes)
                } else {
                    time.advance(deadline - time.nowMs - 1L)
                    assertEquals(banner, notices.state.value.center.banner)
                    time.advance(1L)
                    view.settleShell()
                    assertNull(notices.state.value.center.banner)
                    assertEquals(shade, notices.state.value.shade)
                    assertShade(view)
                    assertTrue(routes.isEmpty())
                }
            }
        }
    }

    private fun openShade(view: ComposeView) {
        val handle = view.shellNodes().single { SemanticsActions.CustomActions in it.config }
        assertTrue(handle.config[SemanticsActions.CustomActions].single { it.label == "Alerts" }.action())
        view.settleShell(8)
        assertShade(view)
    }

    private fun assertShade(view: ComposeView) {
        assertTrue(pull.shown && pull.ready && pull.fraction == 1f)
        assertTrue("Date" in view.shellText())
        assertTrue(view.shellNodes().any { it.noticeDescription()?.contains("Second") == true })
    }

    private fun reopen(
        view: ComposeView,
        old: Button,
    ) {
        pull.dismiss()
        view.settleShell(8)
        assertFalse(pull.shown)
        old.assertInactive()
        Button(view).clickOnce()
    }

    private class Button(
        view: ComposeView,
    ) {
        private val card = assertNotNull(view.bannerHost()).getChildAt(0) as ComposeView
        private val id = card.shellNodes().single { it.noticeDescription()?.contains("Second") == true }.id
        private val provider = assertNotNull(card.getChildAt(0).accessibilityNodeProvider)

        fun perform(action: Int) = provider.performAction(id, action, null)

        private fun focused() = provider.createAccessibilityNodeInfo(id)?.isAccessibilityFocused == true

        fun focus() {
            assertTrue(card.requestFocusFromTouch())
            assertTrue(perform(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
        }

        fun clickOnce() {
            assertTrue(perform(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
            assertTrue(perform(AccessibilityNodeInfo.ACTION_CLICK))
            assertFalse(perform(AccessibilityNodeInfo.ACTION_CLICK))
        }

        fun assertFocused() = assertTrue(card.hasFocus() && focused())

        fun assertInactive() {
            assertFalse(card.hasFocus() || focused())
            assertFalse(perform(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
            assertFalse(focused())
            assertFalse(perform(AccessibilityNodeInfo.ACTION_CLICK))
            assertFalse(perform(AccessibilityNodeInfo.ACTION_DISMISS))
        }
    }

    @Composable
    private fun phone(
        notices: SessionNotices,
        open: (Ctx) -> Unit,
    ) {
        val theme = arrivalTheme()
        noticeWindow(notices, openingApp = false)
        pull = rememberShadePull { snap() }
        sessionShade(notices, pull, theme.shade("Date"), open) {
            val alerts = sessionAlertContents(notices, theme.alert, BannerMotion(0, true), theme.pill, open)
            Column(Modifier.fillMaxSize()) {
                statusBar(clock, profile, Studio.type.meta, pull.openHandle("Alerts")) {}
                phonePage(inbox.pageLayout(), alerts.transient, Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxWidth().reportPhoneHeader().height(48.dp))
                        Box(Modifier.fillMaxWidth().height(48.dp))
                    }
                }
            }
        }
    }
}
