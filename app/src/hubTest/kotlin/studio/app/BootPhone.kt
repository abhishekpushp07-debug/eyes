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
    return shows(title.places[place.value] ?: place.value)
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

private const val FRAME_MS = 16L
private const val FIRST = 0
