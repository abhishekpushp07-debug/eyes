package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.gesture.SwipeReply
import studio.apps.chat.gesture.SwipeTarget
import studio.apps.chat.gesture.replyBubble
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.conversationBubble
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Actual bubble bounds and horizontal distance are measured at mdpi.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class ReplyBubbleTest {
    @Test
    fun messageNodeAndArmedSwipeUseTheSameReply() {
        val phrase = "Answer this line"
        var replies = 0
        var ticks = 0
        val swipe = SwipeReply(false, { ticks++ }, { replies++ })
        val target = SwipeTarget(swipe, false) { false }
        val ink = BubbleInk(Color.Blue.value.toLong(), 0, 0, 0, 0)
        val style = BubbleStyle(BubbleSpec.corners(false, true, 1f), ink, "Sample message")
        val input = BubbleInput(1, "Sample message", null, "09:00")
        withConversation(content = {
            val cache = rememberRowLayouts(360, 0, RowCacheBudget(3, 6), style = { TextStyle(fontSize = 16.sp) })
            val prepared = cache.prepare(input)
            val paths = rememberBubblePaths()
            Box {
                target.replyBubble(phrase, true, {}) {
                    conversationBubble(prepared, style, paths)
                }
            }
        }) { view ->
            val message = view.chatNodes().single { it.chatLabel() == style.description }
            val action = message.config[SemanticsActions.CustomActions].single()
            assertEquals(phrase, action.label)
            assertTrue(action.action())
            assertEquals(1, replies)
            assertEquals(0, ticks)
            swipe.begin(false)
            swipe.move(60f, 0f)
            swipe.end()
            assertEquals(2, replies)
            assertEquals(1, ticks)
        }
    }
}
