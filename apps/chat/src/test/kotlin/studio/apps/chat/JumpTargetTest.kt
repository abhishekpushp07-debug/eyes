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
import studio.apps.chat.timeline.JumpMotion
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.jumpTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Exact target keys, frame counts and measured pixel offsets on the 240 px viewport.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class JumpTargetTest {
    private val list = LazyListState()
    private val motion = JumpMotion()
    private val rows = mutableStateOf(feed(80))

    private fun feed(count: Long) = Timeline((1L..count).toList(), { it }, { RowKind.BUBBLE })

    @Test
    fun farJumpCorrectsTheEstimatedHeightAndReducedMotionKeepsTheTintSteady() {
        withConversation(ChatViewport(height = 240), content = {
            jumpTarget(10L, rows.value, list, motion, reduced = true)
            conversationTimeline(rows.value, list) { key ->
                Spacer(Modifier.fillMaxWidth().height(if (key == 10L) 80.dp else 40.dp))
            }
        }) { view ->
            view.settleChat(6)
            val target = list.layoutInfo.visibleItemsInfo.single { it.key == 10L }
            assertEquals(80, target.offset)
            val active = motion.tint(10L)
            assertTrue(active > 0f)
            assertEquals(0f, motion.tint(11L))
            view.settleChat(12)
            assertEquals(active, motion.tint(10L))
            view.settleChat(48)
            assertEquals(0f, motion.tint(10L))
        }
    }

    @Test
    fun anUnrevealedTargetDoesNotBecomeActiveWhenItLaterArrives() {
        withConversation(ChatViewport(height = 240), content = {
            jumpTarget(81L, rows.value, list, motion, reduced = true)
            conversationTimeline(rows.value, list) {
                Spacer(Modifier.fillMaxWidth().height(40.dp))
            }
        }) { view ->
            list.requestScrollToItem(20)
            view.layoutChat()
            val before =
                list.layoutInfo.visibleItemsInfo
                    .first()
                    .key
            rows.value = feed(81)
            view.layoutChat()
            assertEquals(
                before,
                list.layoutInfo.visibleItemsInfo
                    .first()
                    .key,
            )
            assertEquals(0f, motion.tint(81L))
        }
    }
}
