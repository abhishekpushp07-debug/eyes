package studio.surfaces.unlock

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView

/** One hand on the glass, with one finger or two. */
@Suppress("MagicNumber") // A stroke of four steps, 16 ms each.
internal class Hand(
    private val glass: ComposeView,
) {
    private val start = SystemClock.uptimeMillis()
    private var step = 0
    private var first = Offset.Zero
    private var second: Offset? = null

    fun down(at: Offset) = touch(MotionEvent.ACTION_DOWN) { first = at }

    fun up() = touch(MotionEvent.ACTION_UP) {}

    fun moves(
        to: Offset,
        other: Offset? = second,
    ) {
        val from = first
        for (part in 1..4) {
            touch(MotionEvent.ACTION_MOVE) {
                first = from + (to - from) * (part / 4f)
                second = other
            }
        }
    }

    fun second(
        at: Offset,
        action: Int,
    ) {
        touch(action or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)) { second = at }
        if (action == MotionEvent.ACTION_POINTER_UP) second = null
    }

    private fun touch(
        action: Int,
        change: () -> Unit,
    ) {
        change()
        val at = listOfNotNull(first, second)
        val event =
            MotionEvent.obtain(
                start,
                start + 16L * step++,
                action,
                at.size,
                Array(at.size) { index -> MotionEvent.PointerProperties().apply { id = index } },
                Array(at.size) { index ->
                    MotionEvent.PointerCoords().apply {
                        x = at[index].x
                        y = at[index].y
                        pressure = 1f
                    }
                },
                0,
                0,
                1f,
                1f,
                0,
                0,
                0,
                0,
            )
        try {
            glass.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }
}
