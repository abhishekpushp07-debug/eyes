package studio.app

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import kotlin.test.assertTrue

internal fun StudioActivity.nodes(): Sequence<SemanticsNode> =
    window.decorView
        .composeRoot()
        ?.semanticsOwner
        ?.rootSemanticsNode
        ?.walk() ?: emptySequence()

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

internal fun StudioActivity.shows(text: String): Boolean = nodes().any { it.hasText(text) }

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

internal fun StudioActivity.tap(text: String) {
    val action =
        nodes()
            .filter { it.hasText(text) }
            .firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick)?.action }
    assertTrue(action())
}

internal fun SemanticsNode.hasText(text: String): Boolean =
    config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }

private fun SemanticsNode.walk(): Sequence<SemanticsNode> =
    sequence {
        yield(this@walk)
        for (child in children) yieldAll(child.walk())
    }

private fun View.composeRoot(): ViewRootForTest? =
    when (this) {
        is ViewRootForTest -> this
        is ViewGroup -> (FIRST until childCount).firstNotNullOfOrNull { getChildAt(it).composeRoot() }
        else -> null
    }

// Bound each wait to twelve seconds on the test clock, independent of host load.
private const val FRAME_MS = 16L
private const val FIRST = 0
