package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.gesture.SwipeLayer
import studio.apps.chat.gesture.SwipeReply
import studio.apps.chat.gesture.SwipeTarget
import studio.apps.chat.gesture.swipeReply
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Capture an actual graphics layer before and after a 60 dp shift.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class SwipeLayerTest {
    @Test
    fun translationReadsOnlyTheLayer() {
        val layer = SwipeLayer()
        val target = SwipeTarget(SwipeReply(false, {}, {}), false) { false }
        var count = 0
        withConversation(content = {
            Box {
                swipeReply(target, {}, layer = layer) {
                    SideEffect { count++ }
                    Box(Modifier.size(48.dp).background(Color.Blue))
                }
            }
        }) { view ->
            assertEquals(Color.Blue.toArgb(), view.captureChat().getPixel(20, 20))
            layer.dragTo(60f)
            view.settleChat()
            assertEquals(Color.Blue.toArgb(), view.captureChat().getPixel(80, 20))
            assertEquals(1, count)
        }
    }

    @Test
    fun verticalAndReservedGesturesDoNotReplayACompletedSwipe() {
        val layer = SwipeLayer()
        var ticks = 0
        var replies = 0
        val target = SwipeTarget(SwipeReply(false, { ticks++ }, { replies++ }), false) { it < 8f }
        withConversation(content = {
            Box {
                swipeReply(target, {}, layer = layer) {
                    Box(Modifier.size(180.dp, 110.dp).background(Color.Blue))
                }
            }
        }) { view ->
            view.drag(20f, 80f, 20f)
            assertTrue(layer.offset > 0f)
            assertEquals(1, replies)
            view.settleChat(70)
            assertEquals(0f, layer.offset)
            view.drag(20f, 21f, 90f)
            view.settleChat(1)
            assertEquals(0f, layer.offset)
            view.drag(2f, 82f, 20f)
            view.settleChat(1)
            assertEquals(0f, layer.offset)
            assertEquals(1, ticks)
            assertEquals(1, replies)
        }
    }

    @Test
    fun reservedEdgeUsesTheCurrentParentTranslationAtTouchDown() {
        val shift = mutableFloatStateOf(0f)
        val touches = mutableListOf<Float>()
        val target = SwipeTarget(SwipeReply(false, {}, {}), false) { touches.add(it) }
        withConversation(content = {
            Box(Modifier.graphicsLayer { translationX = shift.floatValue }) {
                swipeReply(target, {}) { Box(Modifier.size(180.dp, 110.dp)) }
            }
        }) { view ->
            view.drag(20f, 75f, 20f)
            shift.floatValue = 30f
            view.settleChat()
            view.drag(50f, 105f, 20f)
            assertEquals(2, touches.size)
            assertEquals(30f, touches.last() - touches.first())
        }
    }

    private fun ComposeView.drag(
        startX: Float,
        endX: Float,
        endY: Float,
    ) {
        val start = SystemClock.uptimeMillis()

        fun send(
            action: Int,
            x: Float,
            y: Float,
        ) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, y, 0)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
        send(MotionEvent.ACTION_DOWN, startX, 20f)
        settleChat(1)
        send(MotionEvent.ACTION_MOVE, endX, endY)
        settleChat(1)
        send(MotionEvent.ACTION_UP, endX, endY)
    }
}
