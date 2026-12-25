package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker

/** The newest timeline slot shares its selector with the list preview and conversation header. */
@Composable
internal fun typingRows(
    presence: TypingPresence,
    style: TypingStyle,
    still: Boolean = false,
    modifier: Modifier = Modifier,
    measure: (TypingSpeaker) -> Modifier = { Modifier },
) {
    if (!LocalChatSkin.current.typing) return
    val frame = presence.frame.value
    if (!frame.active) return
    Column(modifier) {
        for (speaker in frame.speakers) {
            key(speaker.id) {
                val row = remember(presence, speaker, style) { style.copy(description = presence.description(speaker)) }
                typingRow(speaker.name.takeIf { presence.group }, row, measure(speaker), still)
            }
        }
    }
}
