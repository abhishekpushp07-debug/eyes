package studio.apps.chat.gesture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.kernel.Lexicon
import studio.script.model.LexKeys

@Composable
internal fun SwipeTarget.showWithLexicon(
    lexicon: Lexicon,
    text: Boolean,
    glyph: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val action = remember(lexicon) { lexicon.text(LexKeys.LIVE_REPLY_ACTION) }
    replyBubble(action, text, glyph, content)
}
