package studio.ui.phone.notify

import android.content.Context
import android.view.View
import android.view.ViewGroup.LayoutParams
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

@Composable
internal fun bannerAccessibilityEnabled(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var enabled by remember(manager) { mutableStateOf(manager?.isEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.AccessibilityStateChangeListener { enabled = it }
        manager?.addAccessibilityStateChangeListener(listener)
        enabled = manager?.isEnabled == true
        onDispose { manager?.removeAccessibilityStateChangeListener(listener) }
    }
    return enabled
}

/** The Android parent receives events from the banner's single virtual accessibility button. */
internal class BannerAccessibilityHost(
    context: Context,
    private val focus: (Boolean) -> Unit,
) : FrameLayout(context) {
    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onRequestSendAccessibilityEvent(
        child: View,
        event: AccessibilityEvent,
    ): Boolean {
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED -> focus(true)
            AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED -> focus(false)
        }
        return super.onRequestSendAccessibilityEvent(child, event)
    }
}

@Composable
internal fun accessibleBanner(
    modifier: Modifier,
    focus: (Boolean) -> Unit,
    content: @Composable () -> Unit,
) {
    val parent = rememberCompositionContext()
    val report by rememberUpdatedState(focus)
    val card by rememberUpdatedState(content)
    DisposableEffect(Unit) { onDispose { report(false) } }
    AndroidView(
        modifier = modifier,
        factory = { context ->
            BannerAccessibilityHost(context) { report(it) }.apply {
                val view = ComposeView(context)
                view.setParentCompositionContext(parent)
                view.setContent { card() }
                addView(view, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            }
        },
    )
}
