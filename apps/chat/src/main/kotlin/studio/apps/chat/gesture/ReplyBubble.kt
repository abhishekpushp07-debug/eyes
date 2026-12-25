package studio.apps.chat.gesture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import studio.apps.chat.composer.replyAction

/** A text bubble owns its own message description, click, long press and accessible reply. */
internal val LocalMessageReply = staticCompositionLocalOf<Modifier> { Modifier }

@Composable
internal fun SwipeTarget.replyBubble(
    label: String,
    text: Boolean,
    glyph: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val action = Modifier.replyAction(label, reply.onReply)
    if (text) {
        CompositionLocalProvider(LocalMessageReply provides action) {
            swipeReply(this@replyBubble, glyph, content = content)
        }
    } else {
        swipeReply(this, glyph, action, content = content)
    }
}
