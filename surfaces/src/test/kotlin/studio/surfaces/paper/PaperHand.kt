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
    private var fingers = emptyList<Int>()

    fun down(points: List<Offset>) {
        down = SystemClock.uptimeMillis()
        time = down
        at = emptyList()
        fingers = emptyList()
        points.forEach(::more)
    }

    /** One more finger comes down, the others stay where they are. */
    fun more(point: Offset) {
        val first = at.isEmpty()
        fingers = fingers + (fingers.maxOrNull()?.inc() ?: FIRST)
        at = at + point
        send(if (first) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN, at.lastIndex)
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
        for (index in at.indices.reversed()) up(index)
    }

    /** One of the fingers that are down goes, the others stay. */
    fun up(index: Int) {
        send(if (at.size == ONE) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP, index)
        at = at.filterIndexed { other, _ -> other != index }
        fingers = fingers.filterIndexed { other, _ -> other != index }
    }

    /** The phone takes the hand away, as for a call. */
    fun cancel() {
        send(MotionEvent.ACTION_CANCEL)
        at = emptyList()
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
                Array(at.size) { index -> MotionEvent.PointerProperties().apply { id = fingers[index] } },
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
        const val ONE = 1
        const val NONE = 0
        const val FULL = 1f
        const val STEPS = 20
        const val STEP_MS = 8L
    }
}
