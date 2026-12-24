package studio.apps.chat.gesture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextLayoutResult
import studio.apps.chat.composer.replyAction
import studio.apps.chat.timeline.BubblePaths
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.PreparedBubble
import studio.apps.chat.timeline.conversationBubble

@Stable
internal class ReplyBubble(
    private val prepared: PreparedBubble<TextLayoutResult>,
    private val style: BubbleStyle,
    private val paths: BubblePaths<Path>,
) {
    /** Use the translated action on the message itself, alongside the message's own description. */
    @Composable
    fun show(
        target: SwipeTarget,
        label: String,
        glyph: @Composable () -> Unit,
        modifier: Modifier = Modifier,
        tint: () -> Float = { CLEAR },
    ) {
        swipeReply(target, glyph, modifier) {
            val action = Modifier.replyAction(label, target.reply.onReply)
            conversationBubble(prepared, style, paths, action, tint)
        }
    }

    private companion object {
        const val CLEAR = 0f
    }
}
