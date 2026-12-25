package studio.app

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import kotlin.test.assertTrue

internal fun StudioActivity.hasPhone(): Boolean {
    val session = (host?.state?.value as? RootState.InTitle)?.session ?: return false
    val state = session.state.value
    val minute = state.view.storyClock ?: state.view.nextTimed ?: return false
    if (!shows(minute.clock.format())) return false
    if (state.director.locked) return shows(minute.date.format())
    val place = state.director.scene?.place ?: return true
    val title = host?.title?.value ?: return false
    val heading = title.places[place.value]?.takeIf { it.isNotBlank() }
    return if (heading == null) !shows(place.value) else shows(heading)
}

/** Send a physical tap where an underlying control would still be clickable through plain wallpaper. */
internal fun StudioActivity.tapAt(position: Offset) {
    val start = SystemClock.uptimeMillis()
    for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
        val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, position.x, position.y, FIRST)
        try {
            assertTrue(dispatchTouchEvent(event))
        } finally {
            event.recycle()
        }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MS))
    }
}

internal fun StudioActivity.swipeToUnlock(frames: ActivityFrames) {
    val down = SystemClock.uptimeMillis()
    for (step in FIRST..DRAG_STEPS) {
        val action =
            when (step) {
                FIRST -> MotionEvent.ACTION_DOWN
                DRAG_STEPS -> MotionEvent.ACTION_UP
                else -> MotionEvent.ACTION_MOVE
            }
        val y = LOCK_START - step * DRAG_STEP
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, LOCK_X, y, FIRST)
        try {
            dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
        frames.step()
    }
}

private const val FRAME_MS = 16L
private const val FIRST = 0
private const val DRAG_STEPS = 12
private const val LOCK_X = 200f
private const val LOCK_START = 500f
private const val DRAG_STEP = 25f
