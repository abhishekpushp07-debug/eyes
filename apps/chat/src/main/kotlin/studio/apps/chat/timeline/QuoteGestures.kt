package studio.apps.chat.timeline

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import studio.apps.chat.composer.LocalArchivedConversation
import studio.apps.chat.composer.LocalCanQuote
import studio.apps.chat.composer.LocalConversationProof
import studio.apps.chat.composer.LocalQuote
import studio.apps.chat.gesture.SwipeReply
import studio.apps.chat.gesture.SwipeTarget
import studio.apps.chat.gesture.showWithLexicon
import studio.apps.chat.live.ChatCues
import studio.apps.chat.live.ChatEvent
import studio.apps.chat.media.LocalMediaWords
import studio.apps.chat.media.rendererKey
import studio.apps.chat.proof.ProofGestures
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons

@Stable
internal class QuoteGestures(
    private val tick: () -> Unit,
    private val quote: (Item.Bubble) -> Unit,
    private val selectableText: Boolean = false,
    private val reserved: (Float) -> Boolean,
) {
    private val proofGestures = ProofGestures(reserved, tick)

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
            val selected = selectableText && item.body is Body.Text
            proof.CurrentBubble(item, outgoing, proofGestures, selected, content)
            return
        }
        val canQuote = LocalCanQuote.current
        val swipe =
            remember(this, item, outgoing, canQuote) {
                val action = SwipeReply(outgoing, tick, canQuote) { quote(item) }
                SwipeTarget(action, outgoing, reserved)
            }
        val photos = LocalEarlierAccess.current?.photos
        val route =
            if (photos != null && item.body.rendererKey() in PICTURES) {
                remember(photos, swipe, item, canQuote) { PhotoRoute(photos, item.seq, canQuote) }
            } else {
                null
            }
        val text =
            if (photos != null && selectableText && item.body is Body.Text) {
                remember(photos, swipe, item, canQuote) { TextRoute(photos, item.seq, canReply = canQuote) }
            } else {
                null
            }
        CompositionLocalProvider(LocalPhotoRoute provides route, LocalTextRoute provides text) {
            swipe.showWithLexicon(LocalMediaWords.current, item.body is Body.Text, { Icon(Icons.Reply, null) }, content)
        }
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
        QuoteGestures({ cues.request(ChatEvent.SWIPE) }, quote, selectableText = true) { x ->
            x < bounds.getLeft(density, direction) || x >= root.width - bounds.getRight(density, direction)
        }
    }
}

private const val FIRST_LIVE_SEQUENCE = 0

/** One picture that is a touch target of its own. */
private val PICTURES = setOf("photo", "video")
