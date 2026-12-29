package studio.ui.phone.clock

import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

private const val ANY_WAIT_MS = 1_000
private const val NOTHING = 0

/** The phone itself says that its owner needs time: a spoken screen, switches instead of a finger, or longer waits. */
@Composable
public fun needsTime(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) } ?: return false
    var needs by remember(manager) { mutableStateOf(manager.needsTime) }
    DisposableEffect(manager) {
        val changed = AccessibilityManager.AccessibilityStateChangeListener { needs = manager.needsTime }
        val spoken = AccessibilityManager.TouchExplorationStateChangeListener { needs = manager.needsTime }
        manager.addAccessibilityStateChangeListener(changed)
        manager.addTouchExplorationStateChangeListener(spoken)
        onDispose {
            manager.removeAccessibilityStateChangeListener(changed)
            manager.removeTouchExplorationStateChangeListener(spoken)
        }
    }
    return needs
}

private val AccessibilityManager.needsTime: Boolean get() = isTouchExplorationEnabled || switches || waitsLonger

/** Whoever moves by a switch has a service that takes the keys. Password keepers and the like have none of that. */
private val AccessibilityManager.switches: Boolean
    get() =
        getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .orEmpty()
            .any { it.capabilities and AccessibilityServiceInfo.CAPABILITY_CAN_REQUEST_FILTER_KEY_EVENTS != NOTHING }

/** "Time to take action" in the settings of Android. */
private val AccessibilityManager.waitsLonger: Boolean
    get() =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            getRecommendedTimeoutMillis(ANY_WAIT_MS, AccessibilityManager.FLAG_CONTENT_CONTROLS) > ANY_WAIT_MS
