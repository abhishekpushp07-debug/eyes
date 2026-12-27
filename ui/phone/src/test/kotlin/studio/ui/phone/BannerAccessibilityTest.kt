package studio.ui.phone

import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.world.Ctx
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.sessionAlertContents
import studio.ui.phone.notify.sessionAlerts
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.pageLayout
import studio.ui.phone.shell.phonePage
import studio.ui.phone.shell.reportPhoneHeader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Deterministic notice times and virtual wait steps.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BannerAccessibilityTest {
    private val page = mutableStateOf(Modifier.fillMaxSize())

    @Test
    fun virtualAccessibilityFocusHoldsTheBannerUntilCleared() =
        withFocusedBanner {
            val expected = frame.center.banner
            advance(5_000L)
            assertEquals(expected, frame.center.banner)
            assertTrue(perform(AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS))
            advance(0L)
            assertNull(frame.center.banner)
        }

    @Test
    fun keyboardFocusHoldsTheBannerWithoutTouchExploration() =
        withFocusedBanner(touchExploration = false) {
            val expected = assertNotNull(frame.center.banner)
            keyboardFocus(true)
            advance(5_000L)
            assertEquals(expected, frame.center.banner)
            keyboardFocus(false)
            advance(0L)
            assertNull(frame.center.banner)
            assertTrue(routes.isEmpty())
        }

    @Test
    fun releasingEitherFocusPreservesTheOtherAfterTimeout() =
        withFocusedBanner {
            val expected = assertNotNull(frame.center.banner)
            keyboardFocus(true)
            advance(5_000L)
            keyboardFocus(false)
            advance(0L)
            assertEquals(expected, frame.center.banner)
            keyboardFocus(true)
            assertTrue(perform(AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS))
            advance(0L)
            assertEquals(expected, frame.center.banner)
            keyboardFocus(false)
            advance(0L)
            assertNull(frame.center.banner)
            assertTrue(routes.isEmpty())
        }

    @Test
    fun virtualClickRoutesExactlyOnce() =
        withFocusedBanner {
            assertTrue(perform(AccessibilityNodeInfo.ACTION_CLICK))
            assertFalse(perform(AccessibilityNodeInfo.ACTION_CLICK))
            advance(0L)
            assertEquals(listOf<Ctx>(group), routes)
        }

    @Test
    fun virtualDismissLeavesTheShadeRowWithoutRouting() =
        withFocusedBanner {
            val banner = assertNotNull(frame.center.banner)
            val shade = frame.shade
            assertTrue(shade.flatten().any { it.seq == banner.seq })
            assertTrue(perform(AccessibilityNodeInfo.ACTION_DISMISS))
            assertFalse(perform(AccessibilityNodeInfo.ACTION_DISMISS))
            assertFalse(perform(AccessibilityNodeInfo.ACTION_CLICK))
            advance(0L)
            assertNull(frame.center.banner)
            assertEquals(shade, frame.shade)
            assertTrue(routes.isEmpty())
        }

    @Test
    @Config(qualifiers = "w412dp-h915dp-mdpi")
    fun unplacedBannerRejectsStaleVirtualActionsAndRecoversWhenItFits() =
        withFocusedBanner(inPage = true) {
            val expected = assertNotNull(frame.center.banner)
            assertTrue(slot.layoutInfo.isPlaced)
            assertTrue(assertNotNull(provider.createAccessibilityNodeInfo(button.id)).isAccessibilityFocused)

            fun exact(px: Int) = View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY)
            view.measure(exact(view.width), exact(159))
            view.layout(0, 0, view.width, 159)
            assertFalse(slot.layoutInfo.isPlaced)
            assertFalse(perform(AccessibilityNodeInfo.ACTION_CLICK))
            view.resizeShell(view.width, 159)
            assertFalse(slot.layoutInfo.isPlaced)
            assertInactive()
            advance(0L)
            assertEquals(expected, frame.center.banner)
            assertTrue(routes.isEmpty())

            view.resizeShell(view.width, 160)
            assertTrue(slot.layoutInfo.isPlaced)
            openRestored()
        }

    @Test
    @Config(qualifiers = "w412dp-h915dp-mdpi")
    fun losingTheSlotReleasesBothFocusHoldsAtTheOriginalDeadline() =
        withFocusedBanner(inPage = true) {
            keyboardFocus(true)
            val shade = frame.shade
            val expected = assertNotNull(frame.center.banner)
            advance(5_000L)
            assertEquals(expected, frame.center.banner)
            view.resizeShell(view.width, 159)
            advance(0L)
            assertNull(frame.center.banner)
            view.resizeShell(view.width, 160)
            assertNull(view.bannerHost())
            assertEquals(shade, frame.shade)
            assertTrue(routes.isEmpty())
        }

    @Test
    @Config(qualifiers = "w412dp-h915dp-mdpi")
    fun fullyClippedSlotRetiresTheOldButtonUntilOnePixelReturns() = clipBanner(reveal = true)

    @Test
    @Config(qualifiers = "w412dp-h915dp-mdpi")
    fun fullyClippedSlotReleasesBothFocusHoldsAtTheOriginalDeadline() = clipBanner(reveal = false)

    private fun clipBanner(reveal: Boolean) {
        // Keep the page at y0 and 160 px tall while only its ancestor's top edge moves.
        fun crop(top: Int) {
            page.value =
                Modifier
                    .fillMaxSize()
                    .padding(top = top.dp)
                    .clipToBounds()
                    .wrapContentHeight(Alignment.Top, unbounded = true)
                    .height(160.dp)
                    .offset(y = (-top).dp)
        }
        crop(0)
        withFocusedBanner(inPage = true) {
            keyboardFocus(true)
            val shade = frame.shade
            val expected = assertNotNull(frame.center.banner)
            val deadline = assertNotNull(frame.center.queue.deadlineMs())
            advance(500L)
            crop(112)
            view.settleShell()
            assertTrue(slot.layoutInfo.isPlaced)
            assertTrue(slot.boundsInRoot.isEmpty)
            assertInactive()
            advance(0L)
            assertEquals(expected, frame.center.banner)
            assertEquals(deadline, frame.center.queue.deadlineMs())
            assertEquals(shade, frame.shade)
            assertTrue(routes.isEmpty())
            if (reveal) {
                crop(111)
                view.settleShell()
                assertEquals(1f, slot.boundsInRoot.height)
                assertInactive()
                openRestored()
            } else {
                advance(deadline - nowMs() - 1L)
                assertEquals(expected, frame.center.banner)
                advance(1L)
                assertNull(frame.center.banner)
                assertEquals(shade, frame.shade)
                assertTrue(routes.isEmpty())
            }
        }
    }

    @Composable
    private fun bannerPage(
        inPage: Boolean,
        notices: SessionNotices,
        open: (Ctx) -> Unit,
    ) {
        val theme = arrivalTheme()
        if (!inPage) return sessionAlerts(notices, theme.alert, BannerMotion(0, true), theme.pill, open)
        val alerts = sessionAlertContents(notices, theme.alert, BannerMotion(0, true), theme.pill, open)
        val inbox = PhoneReducer.reduce(PhoneUiState(locked = false), PhoneAction.OpenApp(app, AppRoute(app)))
        phonePage(inbox.pageLayout(), {
            Box(Modifier.testTag("slot")) { alerts.transient() }
        }, page.value) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().reportPhoneHeader().height(48.dp))
                Box(Modifier.fillMaxWidth().height(48.dp))
            }
        }
    }

    private fun withFocusedBanner(
        touchExploration: Boolean = true,
        inPage: Boolean = false,
        verify: FocusedBanner.() -> Unit,
    ) {
        enableAccessibility(touchExploration)
        val script =
            NoticeProgram(
                listOf(
                    Op.Enter(chat),
                    Op.Say(sender, Body.Text("First"), StoryInstant(360L)),
                    Op.Enter(group),
                    Op.Say(sender, Body.Text("Second"), StoryInstant(361L)),
                ),
                follow = true,
            )
        script.session().use { time ->
            val notices = SessionNotices(time.director, script.title, time.clock, time.scope)
            time.advanceUntilIdle()
            notices.tap(notices.state.value.playback, NoticeTarget.Open(chat)) {}
            val limit = time.nowMs + 10_000L
            while (notices.state.value.center.banner == null && time.nowMs < limit) time.advance(10L)
            assertNotNull(notices.state.value.center.banner)
            val routes = mutableListOf<Ctx>()
            withShell({
                bannerPage(inPage, notices) { context ->
                    routes.add(context)
                    time.director.intent(Intent.Focus(context))
                }
            }) { view ->
                if (inPage) view.resizeShell(view.width, 160) else view.settleShell()
                val banner =
                    FocusedBanner(notices, routes, view, { time.nowMs }) { elapsed ->
                        time.advance(elapsed)
                        view.settleShell()
                    }
                if (touchExploration) banner.focusVirtual()
                banner.verify()
            }
        }
    }
}
