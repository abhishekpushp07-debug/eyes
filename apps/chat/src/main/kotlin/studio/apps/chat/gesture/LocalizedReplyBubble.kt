package studio.apps.chat.gesture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import studio.kernel.Lexicon
import studio.script.model.LexKeys

private const val CLEAR = 0f

@Composable
internal fun ReplyBubble.showWithLexicon(
    target: SwipeTarget,
    lexicon: Lexicon,
    glyph: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    tint: () -> Float = { CLEAR },
) {
    val action = remember(lexicon) { lexicon.text(LexKeys.LIVE_REPLY_ACTION) }
    show(target, action, glyph, modifier, tint)
}
