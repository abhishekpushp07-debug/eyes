package studio.apps.chat

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.ConversationVisit
import studio.apps.chat.timeline.JumpMotion
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.position
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Synthetic list and mounted viewport.
internal class NoticeDuringMeasureTest {
    @Test
    fun anUntargetedNoticeDuringMeasureReachesTheTail() {
        val rows = Timeline(List(30) { it.toLong() }, { it }, { RowKind.BUBBLE })
        val list = LazyListState(10, 13)
        val visit = ConversationVisit(ChatRoute.Thread(ThreadId("chat"), openedFromNotice = true), null, null, list)
        val jump = JumpMotion()
        val opening = mutableStateOf(false)
        withConversation(ChatViewport(360, 240), {
            conversationTimeline(rows, list) { Spacer(Modifier.fillMaxWidth().height(40.dp)) }
            // A notice can enter composition from a measure pass while the old list is still attached.
            SubcomposeLayout {
                if (opening.value) subcompose(Unit) { visit.position(rows, jump, reduced = true) }
                layout(0, 0) {}
            }
        }) { view ->
            assertEquals(10, list.firstVisibleItemIndex)
            assertEquals(13, list.firstVisibleItemScrollOffset)
            val thread = Thread.currentThread()
            val previous = thread.uncaughtExceptionHandler
            val errors = mutableListOf<Throwable>()
            try {
                thread.uncaughtExceptionHandler = Thread.UncaughtExceptionHandler { _, failure -> errors.add(failure) }
                opening.value = true
                view.layoutChat()
            } finally {
                thread.uncaughtExceptionHandler = previous
            }
            errors.firstOrNull()?.let { throw it }
            assertEquals(0, list.firstVisibleItemIndex)
            assertEquals(0, list.firstVisibleItemScrollOffset)
            assertEquals(
                rows.key(0),
                list.layoutInfo.visibleItemsInfo
                    .first()
                    .key,
            )
        }
    }
}
