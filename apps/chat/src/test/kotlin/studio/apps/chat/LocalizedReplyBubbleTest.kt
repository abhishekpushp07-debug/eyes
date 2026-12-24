package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.gesture.SwipeReply
import studio.apps.chat.gesture.SwipeTarget
import studio.apps.chat.gesture.showWithLexicon
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.conversationBubble
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Fixed mdpi bounds, colours and one synthetic row.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class LocalizedReplyBubbleTest {
    @Test
    fun customActionUsesTheCurrentTitleAndRemainsCallable() {
        val phrase = "Responder a este mensaje"
        val spanish = Lexicons.layered(mapOf(LexKeys.LIVE_REPLY_ACTION to phrase))
        assertTrue(spanish.warnings.isEmpty())
        val words = mutableStateOf(Lexicons.defaults)
        var replies = 0
        val target = SwipeTarget(SwipeReply(false, {}, { replies++ }), false) { false }
        val ink = BubbleInk(Color.Blue.value.toLong(), 0, 0, 0, 0)
        val style = BubbleStyle(BubbleSpec.corners(false, true, 1f), ink, "Hola")
        val input = BubbleInput(1, style.description, null, "09:00")
        withConversation(content = {
            val cache = rememberRowLayouts(360, 0, RowCacheBudget(3, 6), style = { TextStyle(fontSize = 16.sp) })
            val prepared = cache.prepare(input)
            val paths = rememberBubblePaths()
            Box {
                target.showWithLexicon(words.value, true, {}) {
                    conversationBubble(prepared, style, paths)
                }
            }
        }) { view ->
            fun action() =
                view
                    .chatNodes()
                    .single { it.chatLabel() == style.description }
                    .config[SemanticsActions.CustomActions]
                    .single()
            assertEquals("Reply to this message", action().label)
            words.value = spanish.value
            view.settleChat()
            assertEquals(phrase, action().label)
            assertTrue(action().action())
            assertEquals(1, replies)
        }
    }
}
