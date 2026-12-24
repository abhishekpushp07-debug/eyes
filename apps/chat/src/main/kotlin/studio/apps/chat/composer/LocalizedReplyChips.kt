package studio.apps.chat.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.collections.immutable.PersistentList
import studio.kernel.Lexicon
import studio.script.model.LexKeys

private const val SINGLE_OPTION = 1

@Composable
internal fun replyChips(
    options: PersistentList<ReplyOption>,
    style: ComposerStyle,
    lexicon: Lexicon,
    pick: (Int) -> Unit,
) {
    val count = options.size
    val description =
        remember(lexicon, count) {
            if (count == SINGLE_OPTION) {
                lexicon.text(LexKeys.LIVE_TRAY_ONE)
            } else {
                lexicon.text(LexKeys.LIVE_TRAY_COUNT, "count" to count.toString())
            }
        }
    val disabled = remember(lexicon) { lexicon.text(LexKeys.LIVE_DISABLED) }
    replyChips(options, style, description, disabled, pick)
}
