@file:Suppress("MagicNumber") // Pixels and frames of 16 ms, written where they are read.

package studio.ui.phone.lock

import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.MotionEvent.PointerCoords
import android.view.MotionEvent.PointerProperties
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import studio.ui.phone.settleShell

/** The second finger, in the action of an event. */
internal const val SECOND = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT

internal fun ComposeView.key() {
    for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
        dispatchKeyEvent(KeyEvent(action, KeyEvent.KEYCODE_ENTER))
    }
    settleShell()
}

internal fun ComposeView.back() {
    (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
    settleShell()
}

/** One finger from one height to another. Where both are the same it is a press. */
internal fun ComposeView.stroke(
    from: Float,
    to: Float,
) {
    val down = SystemClock.uptimeMillis()
    fingers(MotionEvent.ACTION_DOWN, down, from)
    if (from != to) for (step in 1..8) fingers(MotionEvent.ACTION_MOVE, down, from + (to - from) * step / 8)
    fingers(MotionEvent.ACTION_UP, down, to)
    settleShell(20)
}

internal fun ComposeView.fingers(
    action: Int,
    down: Long,
    vararg heights: Float,
) {
    val who = Array(heights.size) { finger -> PointerProperties().apply { id = finger } }
    val where =
        Array(heights.size) { finger ->
            PointerCoords().apply {
                x = 150f + 50f * finger
                y = heights[finger]
                pressure = 1f
                size = 1f
            }
        }
    val event =
        MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, heights.size, who, where, 0, 0, 1f, 1f, 0, 0, 0, 0)
    dispatchTouchEvent(event)
    event.recycle()
    settleShell(1)
}
