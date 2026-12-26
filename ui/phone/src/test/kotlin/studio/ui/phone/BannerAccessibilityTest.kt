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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Deterministic notice times and virtual wait steps.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BannerAccessibilityTest {
    @Test
    fun virtualAccessibilityFocusHoldsTheBannerUntilCleared() {
        enableBannerScreenReader()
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
            val expected = assertNotNull(notices.state.value.center.banner)
            withShell({
                val theme = arrivalTheme()
                sessionAlerts(notices, theme.alert, BannerMotion(0, true), theme.pill) {}
            }) { view ->
                view.settleShell()
                val container = assertNotNull(view.bannerHost())
                val card = container.getChildAt(0) as ComposeView
                val button = card.shellNodes().single { it.noticeDescription()?.contains("Second") == true }
                val provider = assertNotNull(card.getChildAt(0).accessibilityNodeProvider)
                assertTrue(provider.performAction(button.id, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null))
                time.advance(5_000L)
                assertEquals(expected, notices.state.value.center.banner)
                assertTrue(
                    provider.performAction(button.id, AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS, null),
                )
                time.advance(0L)
                assertNull(notices.state.value.center.banner)
            }
        }
    }
}

internal fun enableBannerScreenReader() {
    val manager = checkNotNull(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java))
    val service = AccessibilityServiceInfo().apply { feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN }
    shadowOf(manager).apply {
        setEnabledAccessibilityServiceList(listOf(service))
        setEnabled(true)
        setTouchExplorationEnabled(true)
    }
}

private const val FIRST_VIEW_CHILD = 0

internal fun View.bannerHost(): BannerAccessibilityHost? {
    if (this is BannerAccessibilityHost) return this
    if (this !is ViewGroup) return null
    return (FIRST_VIEW_CHILD until childCount).firstNotNullOfOrNull { getChildAt(it).bannerHost() }
}
