package studio.apps.chat.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import studio.kernel.Lexicon
import studio.script.model.LexKeys

/** Keep the complete phrase in the title lexicon, including the position of the message. */
@Composable
internal fun composer(
    selector: State<ComposerState>,
    lexicon: Lexicon,
    style: ComposerStyle,
    actions: ComposerActions,
    modifier: Modifier = Modifier,
) {
    val words =
        remember(lexicon) {
            ComposerWords(
                placeholder = lexicon.text(LexKeys.LIVE_PLACEHOLDER),
                send = lexicon.text(LexKeys.LIVE_SEND),
                finish = lexicon.text(LexKeys.LIVE_FINISH),
                message = { body -> lexicon.text(LexKeys.LIVE_MESSAGE, "body" to body) },
            )
        }
    composer(selector, words, style, actions, modifier)
}
