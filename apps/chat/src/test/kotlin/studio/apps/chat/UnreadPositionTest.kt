package studio.apps.chat

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.openAtUnread
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class UnreadPositionTest {
    private val state = LazyListState()
    private val rows = mutableStateOf(feed(40))

    private fun feed(last: Long) = Timeline((1L..last).toList(), { it }, { RowKind.BUBBLE })

    @Test
    fun overflowOpensOnTheFirstUnreadAndAnArrivalDoesNotRepeatTheJump() {
        withConversation(ChatViewport(height = 240), content = {
            openAtUnread(20L, rows.value, state)
            conversationTimeline(rows.value, state) { key ->
                Spacer(Modifier.fillMaxWidth().height(if (key == 20L) 53.dp else 40.dp))
            }
        }) { view ->
            view.settleChat(6)
            val layout = state.layoutInfo
            val target = layout.visibleItemsInfo.single { it.key == 20L }
            assertEquals(80, layout.viewportSize.height - target.offset - target.size)
            state.requestScrollToItem(4)
            view.layoutChat()
            rows.value = feed(41)
            view.settleChat(6)
            assertEquals(
                36L,
                state.layoutInfo.visibleItemsInfo
                    .first()
                    .key,
            )
        }
    }

    @Test
    fun shortUnreadSuffixStaysAtTheBottom() {
        withConversation(ChatViewport(height = 240), content = {
            openAtUnread(38L, rows.value, state)
            conversationTimeline(rows.value, state) { Spacer(Modifier.fillMaxWidth().height(40.dp)) }
        }) { view ->
            view.settleChat(6)
            assertEquals(0, state.firstVisibleItemIndex)
            assertEquals(0, state.firstVisibleItemScrollOffset)
        }
    }
}
