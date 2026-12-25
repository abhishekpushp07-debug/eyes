package studio.apps.chat

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.BottomKind
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.PendingArea
import studio.apps.chat.composer.PendingKind
import studio.apps.chat.composer.bottomArea
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.TimelineAnchor
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.rememberTimelineState
import studio.kernel.ThreadId
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals

// Explicit 100-row thread and a partially visible anchor across a height change.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class BottomAreaTest {
    private val thread = ThreadId("thread")
    private val normal = BottomRequest(thread)
    private val reply = PendingArea(thread, PendingKind.REPLY, true)

    @Test
    fun priorityYieldsOnlyOneConversationControl() {
        val withReply = normal.copy(interaction = reply)
        assertEquals(BottomKind.ACTIONS, withReply.copy(selected = true).resolve())
        assertEquals(BottomKind.OPTIONS, withReply.resolve())
        assertEquals(BottomKind.COMPOSER, normal.resolve())
        assertEquals(BottomKind.READ_ONLY, normal.copy(readOnly = true).resolve())
        for (kind in listOf(PendingKind.TOOL, PendingKind.CARD)) {
            assertEquals(BottomKind.TOOL, normal.copy(interaction = reply.copy(kind = kind)).resolve())
        }
        val proof = normal.copy(interaction = reply.copy(kind = PendingKind.PROOF))
        assertEquals(BottomKind.PROOF, proof.resolve())
        assertEquals(BottomKind.COMPOSER, proof.copy(proofHints = false).resolve())
        assertEquals(BottomKind.COMPOSER, normal.copy(interaction = reply.copy(revealed = false)).resolve())
        assertEquals(BottomKind.COMPOSER, normal.copy(interaction = reply.copy(thread = ThreadId("other"))).resolve())
    }

    @Test
    fun whatStandsAtTheBottomKeepsItsLowerEdgeWhileTheAreaGrowsAndShrinks() {
        val request = mutableStateOf(normal)
        var edge = 0f
        withConversation(content = {
            bottomArea(request.value, false, timeline = {}) { kind ->
                val height = if (kind == BottomKind.COMPOSER) 52.dp else 210.dp
                Spacer(Modifier.fillMaxWidth().height(height).onGloballyPositioned { edge = it.boundsInRoot().bottom })
            }
        }) { view ->
            view.layoutChat()
            for (interaction in listOf(reply, null)) {
                request.value = normal.copy(interaction = interaction)
                repeat(12) {
                    view.settleChat(1)
                    assertEquals(view.height.toFloat(), edge, "Frame $it of ${request.value.resolve()}")
                }
            }
        }
    }

    @Test
    fun expandingTheTrayPreservesTheReaderAnchor() {
        val request = mutableStateOf(normal)
        val rows = Timeline((1L..100L).toList(), { it }, { RowKind.BUBBLE })
        var list: LazyListState? = null
        val shown = mutableListOf<BottomKind>()
        withConversation(content = {
            val state = rememberTimelineState(rows, TimelineAnchor(50, 13))
            list = state
            bottomArea(request.value, false, timeline = {
                conversationTimeline(rows, state) { Spacer(Modifier.fillMaxWidth().height(48.dp)) }
            }) { kind ->
                SideEffect { shown.add(kind) }
                Spacer(Modifier.fillMaxWidth().height(if (kind == BottomKind.COMPOSER) 52.dp else 210.dp))
            }
        }) { view ->
            val state = checkNotNull(list)
            val before = state.layoutInfo.viewportSize.height
            request.value = normal.copy(interaction = reply)
            repeat(3) {
                view.layoutChat()
                assertEquals(50, state.firstVisibleItemIndex)
                assertEquals(13, state.firstVisibleItemScrollOffset)
            }
            assertEquals(158, before - state.layoutInfo.viewportSize.height)
            assertEquals(listOf(BottomKind.COMPOSER, BottomKind.OPTIONS), shown)
            Logger.getLogger("BottomArea").info("compositions=${shown.size}")
        }
    }
}
