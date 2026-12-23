package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.TimelineAnchor
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.rememberTimelineState
import kotlin.test.Test
import kotlin.test.assertEquals

// The anchor and the row height exercise a partially visible row.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class TimelineRenderTest {
    @Test
    fun anchoredRowRetainsItsMeasuredOffsetWhenNewerRowsAppear() {
        val rows = mutableStateOf((1L..100L).toList())
        var observed: LazyListState? = null
        withConversation(content = {
            val list = Timeline(rows.value, { it }, { RowKind.BUBBLE })
            val state = rememberTimelineState(list, TimelineAnchor(50L, 13))
            SideEffect { observed = state }
            conversationTimeline(list, state) { Spacer(Modifier.fillMaxWidth().height(48.dp)) }
        }) { view ->
            view.layoutChat()
            val state = checkNotNull(observed)
            val initial = state.layoutInfo.visibleItemsInfo.associate { it.key to it.offset }
            assertEquals(50, state.firstVisibleItemIndex)
            assertEquals(13, state.firstVisibleItemScrollOffset)
            rows.value += 101L
            view.layoutChat()
            assertEquals(101, state.layoutInfo.totalItemsCount)
            assertEquals(51, state.firstVisibleItemIndex)
            assertEquals(initial, state.layoutInfo.visibleItemsInfo.associate { it.key to it.offset })
        }
    }

    @Test
    fun oneShortRowUsesTheBottomOfTheAvailableViewport() {
        val rows = Timeline(listOf(1L), { it }, { RowKind.BUBBLE })
        withConversation(content = {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                conversationTimeline(rows, rememberTimelineState(rows, null)) {
                    Spacer(Modifier.fillMaxWidth().height(48.dp).background(Color.Blue))
                }
            }
        }) { view ->
            val image = view.captureChat()
            assertEquals(Color.White.toArgb(), image.getPixel(20, 20))
            assertEquals(Color.Blue.toArgb(), image.getPixel(20, image.height - 20))
        }
    }
}
