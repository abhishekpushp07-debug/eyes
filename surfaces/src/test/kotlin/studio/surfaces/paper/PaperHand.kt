package studio.surfaces.paper

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp

/** Fingers on the view itself, as Android sends them. */
internal class PaperHand(
    private val view: View,
) {
    private var down = SystemClock.uptimeMillis()
    private var time = down
    private var at = emptyList<Offset>()

    fun down(points: List<Offset>) {
        down = SystemClock.uptimeMillis()
        time = down
        for (index in points.indices) {
            at = points.take(index.inc())
            send(if (index == FIRST) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN, index)
        }
    }

    /** Every finger goes to its own point, in many small steps as a hand does. */
    fun move(points: List<Offset>) {
        val from = at
        for (step in FIRST..STEPS) {
            at = from.mapIndexed { index, start -> lerp(start, points[index], step.toFloat() / STEPS) }
            send(MotionEvent.ACTION_MOVE)
        }
    }

    fun up() {
        for (index in at.indices.reversed()) {
            send(if (index == FIRST) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP, index)
            at = at.take(index)
        }
    }

    private fun send(
        action: Int,
        finger: Int = FIRST,
    ) {
        time += STEP_MS
        val event =
            MotionEvent.obtain(
                down,
                time,
                action or (finger shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                at.size,
                Array(at.size) { index -> MotionEvent.PointerProperties().apply { id = index } },
                Array(at.size) { index -> at[index].coordinates() },
                NONE,
                NONE,
                FULL,
                FULL,
                NONE,
                NONE,
                InputDevice.SOURCE_TOUCHSCREEN,
                NONE,
            )
        view.dispatchTouchEvent(event)
        event.recycle()
    }

    private fun Offset.coordinates() =
        MotionEvent.PointerCoords().also {
            it.x = x
            it.y = y
            it.pressure = FULL
        }

    private companion object {
        const val FIRST = 0
        const val NONE = 0
        const val FULL = 1f
        const val STEPS = 20
        const val STEP_MS = 8L
    }
}
