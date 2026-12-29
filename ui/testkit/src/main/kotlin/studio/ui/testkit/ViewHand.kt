package studio.ui.testkit

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView

/** Real fingers on the glass: one that moves in small steps, and a second one for a pinch or for getting in the way. */
public class ViewHand(
    private val glass: ComposeView,
) {
    private var start = SystemClock.uptimeMillis()
    private var step = NONE
    private var first = Offset.Zero
    private var second: Offset? = null

    public fun down(at: Offset) {
        start = SystemClock.uptimeMillis()
        step = NONE
        touch(MotionEvent.ACTION_DOWN) { first = at }
    }

    public fun up(): Unit = touch(MotionEvent.ACTION_UP) {}

    public fun moves(
        to: Offset,
        other: Offset? = second,
    ) {
        val from = first
        val beside = second
        for (part in FIRST..STEPS) {
            touch(MotionEvent.ACTION_MOVE) {
                val way = part / STEPS.toFloat()
                first = from + (to - from) * way
                second = other?.let { end -> (beside ?: end).let { it + (end - it) * way } }
            }
        }
    }

    public fun second(
        at: Offset,
        action: Int,
    ) {
        touch(action or (SECOND shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)) { second = at }
        if (action == MotionEvent.ACTION_POINTER_UP) second = null
    }

    public fun tap(at: Offset) {
        down(at)
        up()
    }

    private fun touch(
        action: Int,
        change: () -> Unit,
    ) {
        change()
        val at = listOfNotNull(first, second)
        val fingers = Array(at.size) { index -> MotionEvent.PointerProperties().apply { id = index } }
        val event =
            MotionEvent.obtain(
                start,
                start + FRAME * step++,
                action,
                at.size,
                fingers,
                Array(at.size) { at[it].press() },
                NONE,
                NONE,
                PRECISE,
                PRECISE,
                NONE,
                NONE,
                NONE,
                NONE,
            )
        try {
            glass.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }

    private fun Offset.press() =
        MotionEvent.PointerCoords().also {
            it.x = x
            it.y = y
            it.pressure = PRECISE
        }

    private companion object {
        const val FIRST = 1
        const val STEPS = 4
        const val SECOND = 1
        const val FRAME = 16L
        const val NONE = 0
        const val PRECISE = 1f
    }
}
