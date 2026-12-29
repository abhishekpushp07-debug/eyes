package android.view.accessibility

class AccessibilityEvent {
    val eventType = 0
    companion object {
        const val TYPE_VIEW_ACCESSIBILITY_FOCUSED = 0x8000
        const val TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED = 0x10000
    }
}

class AccessibilityManager {
    val isEnabled = false
    val isTouchExplorationEnabled = false

    fun interface AccessibilityStateChangeListener { fun onAccessibilityStateChanged(enabled: Boolean) }

    fun interface TouchExplorationStateChangeListener { fun onTouchExplorationStateChanged(enabled: Boolean) }

    fun addAccessibilityStateChangeListener(listener: AccessibilityStateChangeListener) = true
    fun removeAccessibilityStateChangeListener(listener: AccessibilityStateChangeListener) = true
    fun addTouchExplorationStateChangeListener(listener: TouchExplorationStateChangeListener) = true
    fun removeTouchExplorationStateChangeListener(listener: TouchExplorationStateChangeListener) = true
}
