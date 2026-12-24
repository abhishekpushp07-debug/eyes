package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.observeBodyTap
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.rememberTimelineState
import kotlin.test.Test
import kotlin.test.assertEquals

// Coordinates exercise a control, empty body, long press, cancellation and a drag across the touch slop.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class ConversationTapTest {
    private val frame = mutableStateOf(Any())
    private val taps = mutableListOf<Any>()
    private val observe = Modifier.observeBodyTap(frame, taps::add)
    private var start = 0L

    @Test
    fun onlyAnUnconsumedTapFromTheSameFrameIsDelivered() {
        var controls = 0
        withConversation(content = {
            Box(observe.fillMaxSize()) {
                Box(Modifier.size(60.dp).clickable { controls++ })
            }
        }) { view ->
            val initial = frame.value
            view.tapAt(20f)
            assertEquals(1, controls)
            assertEquals(emptyList(), taps)
            view.tapAt(120f)
            view.tapAt(120f) { frame.value = Any() }
            view.tapAt(120f) { view.settleChat(90) }
            view.tapAt(120f) { view.touch(MotionEvent.ACTION_MOVE, 240f) }
            view.touch(MotionEvent.ACTION_DOWN, 120f)
            view.touch(MotionEvent.ACTION_CANCEL, 120f)
            assertEquals(listOf(initial), taps)
            view.tapAt(120f)
            assertEquals(listOf(initial, frame.value), taps)
        }
    }

    @Test
    fun listScrollLeavesTheNextShortTapAvailable() {
        val rows = Timeline((1..80).toList(), { it.toLong() }, { RowKind.BUBBLE })
        withConversation(content = {
            conversationTimeline(rows, rememberTimelineState(rows, null), modifier = observe) {
                Box(Modifier.height(80.dp))
            }
        }) { view ->
            view.touch(MotionEvent.ACTION_DOWN, 120f)
            view.touch(MotionEvent.ACTION_MOVE, 120f, 170f)
            view.touch(MotionEvent.ACTION_UP, 120f, 170f)
            view.settleChat(180)
            assertEquals(emptyList(), taps)
            view.tapAt(120f)
            assertEquals(listOf(frame.value), taps)
        }
    }

    private fun ComposeView.tapAt(
        x: Float,
        action: () -> Unit = {},
    ) {
        touch(MotionEvent.ACTION_DOWN, x)
        action()
        touch(MotionEvent.ACTION_UP, x)
    }

    private fun ComposeView.touch(
        action: Int,
        x: Float,
        y: Float = 20f,
    ) {
        if (action == MotionEvent.ACTION_DOWN) start = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, y, 0)
        try {
            dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
        settleChat(1)
    }
}
