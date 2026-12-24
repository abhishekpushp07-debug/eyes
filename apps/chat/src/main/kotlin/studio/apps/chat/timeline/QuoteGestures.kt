package studio.apps.chat.timeline

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import studio.apps.chat.composer.LocalArchivedConversation
import studio.apps.chat.composer.LocalConversationProof
import studio.apps.chat.composer.LocalQuote
import studio.apps.chat.composer.replyAction
import studio.apps.chat.gesture.SwipeReply
import studio.apps.chat.gesture.SwipeTarget
import studio.apps.chat.gesture.swipeReply
import studio.apps.chat.live.ChatCues
import studio.apps.chat.live.ChatEvent
import studio.apps.chat.media.LocalMediaWords
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons

@Stable
internal class QuoteGestures(
    private val tick: () -> Unit,
    private val quote: (Item.Bubble) -> Unit,
    private val reserved: (Float) -> Boolean,
) {
    @Composable
    fun bubble(
        item: Item.Bubble,
        outgoing: Boolean,
        content: @Composable () -> Unit,
    ) {
        if (item.seq < FIRST_LIVE_SEQUENCE || LocalArchivedConversation.current) {
            content()
            return
        }
        val proof = LocalConversationProof.current
        if (proof != null) {
            proof.CurrentBubble(item, outgoing, reserved, tick, content)
            return
        }
        val swipe =
            remember(this, item, outgoing) {
                val action = SwipeReply(outgoing, tick) { quote(item) }
                SwipeTarget(action, outgoing, reserved)
            }
        val label = LocalMediaWords.current.text(LexKeys.LIVE_REPLY_ACTION)
        val accessible = Modifier.replyAction(label, swipe.reply.onReply)
        swipeReply(swipe, { Icon(Icons.Back, null) }, accessible, content = content)
    }
}

/** Resolve the window once per conversation. Insets are only consulted on gesture start. */
@Composable
internal fun rememberQuoteGestures(cues: ChatCues): QuoteGestures {
    val quote = LocalQuote.current
    val root = LocalView.current.rootView
    val bounds = WindowInsets.systemGestures
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    return remember(quote, cues, root, bounds, density, direction) {
        QuoteGestures({ cues.request(ChatEvent.SWIPE) }, quote) { x ->
            x < bounds.getLeft(density, direction) || x >= root.width - bounds.getRight(density, direction)
        }
    }
}

private const val FIRST_LIVE_SEQUENCE = 0
