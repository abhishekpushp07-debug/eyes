package studio.ui.phone

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.world.Ctx
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.notify.BannerAccessibilityHost
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.sessionAlerts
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

    private fun withFocusedBanner(
        touchExploration: Boolean = true,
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
                val theme = arrivalTheme()
                sessionAlerts(notices, theme.alert, BannerMotion(0, true), theme.pill) { context ->
                    routes.add(context)
                    time.director.intent(Intent.Focus(context))
                }
            }) { view ->
                view.settleShell()
                val banner =
                    FocusedBanner(notices, routes, view) { elapsed ->
                        time.advance(elapsed)
                        view.settleShell()
                    }
                if (touchExploration) banner.focusVirtual()
                banner.verify()
            }
        }
    }

    private class FocusedBanner(
        private val notices: SessionNotices,
        val routes: List<Ctx>,
        private val view: ComposeView,
        val advance: (Long) -> Unit,
    ) {
        private val card = assertNotNull(view.bannerHost()).getChildAt(0) as ComposeView
        private val button = card.shellNodes().single { it.noticeDescription()?.contains("Second") == true }
        private val provider get() = assertNotNull(card.getChildAt(0).accessibilityNodeProvider)
        val frame get() = notices.state.value

        fun perform(action: Int): Boolean = provider.performAction(button.id, action, null)

        fun focusVirtual() {
            assertTrue(perform(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
            val node = assertNotNull(provider.createAccessibilityNodeInfo(button.id))
            assertTrue(node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_DISMISS })
        }

        fun keyboardFocus(held: Boolean) {
            if (held) {
                assertTrue(card.requestFocusFromTouch())
            } else {
                // Move input focus outside the card without sending a virtual focus event.
                view.isFocusableInTouchMode = true
                assertTrue(view.requestFocus())
            }
            view.settleShell()
            assertEquals(held, card.hasFocus())
        }
    }
}

internal fun enableBannerScreenReader() = enableAccessibility(touchExploration = true)

private fun enableAccessibility(touchExploration: Boolean) {
    val manager = checkNotNull(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java))
    val service = AccessibilityServiceInfo().apply { feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN }
    shadowOf(manager).apply {
        setEnabledAccessibilityServiceList(listOf(service))
        setEnabled(true)
        setTouchExplorationEnabled(touchExploration)
    }
    assertTrue(manager.isEnabled)
    assertEquals(touchExploration, manager.isTouchExplorationEnabled)
}

private const val FIRST_VIEW_CHILD = 0

internal fun View.bannerHost(): BannerAccessibilityHost? {
    if (this is BannerAccessibilityHost) return this
    if (this !is ViewGroup) return null
    return (FIRST_VIEW_CHILD until childCount).firstNotNullOfOrNull { getChildAt(it).bannerHost() }
}
