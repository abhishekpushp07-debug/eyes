package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.live.TypingPresence

/** The newest timeline slot shares its selector with the list preview and conversation header. */
@Composable
internal fun typingRows(
    presence: TypingPresence,
    style: TypingStyle,
) {
    if (!LocalChatSkin.current.typing) return
    val frame = presence.frame.value
    if (!frame.active) return
    Column {
        for (speaker in frame.speakers) {
            key(speaker.id) {
                val row = remember(presence, speaker, style) { style.copy(description = presence.description(speaker)) }
                typingRow(speaker.name.takeIf { presence.group }, row)
            }
        }
    }
}
