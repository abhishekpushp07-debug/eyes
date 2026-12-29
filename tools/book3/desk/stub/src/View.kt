package android.view

import android.content.Context
import android.view.accessibility.AccessibilityEvent

open class View(val context: Context) {
    var importantForAccessibility = 0
    val viewTreeObserver = ViewTreeObserver()
    open fun onAttachedToWindow() = Unit
    open fun onDetachedFromWindow() = Unit
    fun hasFocus() = false
    fun post(action: Runnable) = true
    fun removeCallbacks(action: Runnable) = true

    companion object { const val IMPORTANT_FOR_ACCESSIBILITY_NO = 2 }
}

open class ViewGroup(context: Context) : View(context) {
    val children = mutableListOf<View>()
    open fun onRequestSendAccessibilityEvent(child: View, event: AccessibilityEvent) = true
    fun addView(child: View, params: LayoutParams) { children += child }

    open class LayoutParams(val width: Int, val height: Int) {
        companion object {
            const val MATCH_PARENT = -1
            const val WRAP_CONTENT = -2
        }
    }

    companion object { const val IMPORTANT_FOR_ACCESSIBILITY_NO = 2 }
}

class ViewTreeObserver {
    fun interface OnGlobalFocusChangeListener { fun onGlobalFocusChanged(old: View?, new: View?) }

    fun addOnGlobalFocusChangeListener(listener: OnGlobalFocusChangeListener) = Unit
    fun removeOnGlobalFocusChangeListener(listener: OnGlobalFocusChangeListener) = Unit
}
