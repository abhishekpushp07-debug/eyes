@file:Suppress("PackageDirectoryMismatch", "unused")

package android.view.accessibility

/** Never handed out: a Context here has no services. */
class AccessibilityManager {
    val isEnabled: Boolean = false
    val isTouchExplorationEnabled: Boolean = false

    fun addAccessibilityStateChangeListener(listener: AccessibilityStateChangeListener): Boolean = false

    fun removeAccessibilityStateChangeListener(listener: AccessibilityStateChangeListener): Boolean = false

    fun addTouchExplorationStateChangeListener(listener: TouchExplorationStateChangeListener): Boolean = false

    fun removeTouchExplorationStateChangeListener(listener: TouchExplorationStateChangeListener): Boolean = false

    fun interface AccessibilityStateChangeListener {
        fun onAccessibilityStateChanged(enabled: Boolean)
    }

    fun interface TouchExplorationStateChangeListener {
        fun onTouchExplorationStateChanged(enabled: Boolean)
    }
}
