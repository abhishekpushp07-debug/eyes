package studio.ui.phone

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import studio.engine.world.Ctx
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.notify.BannerAccessibilityHost
import studio.ui.phone.notify.SessionNotices
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class FocusedBanner(
    val notices: SessionNotices,
    val routes: List<Ctx>,
    val view: ComposeView,
    val nowMs: () -> Long,
    val advance: (Long) -> Unit,
) {
    private val card = assertNotNull(view.bannerHost()).getChildAt(FIRST_VIEW_CHILD) as ComposeView
    val button = card.shellNodes().single { it.noticeDescription()?.contains("Second") == true }
    val provider = assertNotNull(card.getChildAt(FIRST_VIEW_CHILD).accessibilityNodeProvider)
    val frame get() = notices.state.value
    val slot get() = view.shellNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == "slot" }

    fun perform(action: Int): Boolean = provider.performAction(button.id, action, null)

    fun assertInactive() {
        assertFalse(card.hasFocus())
        assertFalse(provider.createAccessibilityNodeInfo(button.id)?.isAccessibilityFocused == true)
        assertFalse(perform(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
        assertFalse(perform(AccessibilityNodeInfo.ACTION_CLICK))
        assertFalse(perform(AccessibilityNodeInfo.ACTION_DISMISS))
    }

    fun openRestored() {
        val restored = FocusedBanner(notices, routes, view, nowMs, advance)
        restored.focusVirtual()
        assertTrue(restored.perform(AccessibilityNodeInfo.ACTION_CLICK))
        assertFalse(restored.perform(AccessibilityNodeInfo.ACTION_CLICK))
        advance(FLUSH_PENDING_MS)
        assertEquals(listOf<Ctx>(group), routes)
    }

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

internal fun enableBannerScreenReader() = enableAccessibility(touchExploration = true)

internal fun enableAccessibility(touchExploration: Boolean) {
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
private const val FLUSH_PENDING_MS = 0L

internal fun View.bannerHost(): BannerAccessibilityHost? {
    if (this is BannerAccessibilityHost) return this
    if (this !is ViewGroup) return null
    return (FIRST_VIEW_CHILD until childCount).firstNotNullOfOrNull { getChildAt(it).bannerHost() }
}
