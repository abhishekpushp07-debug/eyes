package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.apps.chat.anonymousContacts
import studio.apps.chat.live.UnknownLabels
import studio.apps.chat.live.unknownStrip
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.isAnonymousNumber

private const val OLDEST = 0

/** The strip shares the oldest row's lifetime, so scrolling moves it away with that row. */
@Composable
internal fun MessageGraphics.unknownStrip(
    host: AppPluginHost,
    index: Int,
) {
    if (index != OLDEST) return
    val roster = host.title.cast
    val anonymous = remember(cast.thread, roster) { cast.thread.isAnonymousNumber(roster.anonymousContacts()) }
    if (!anonymous) return
    val words = host.lex
    val labels =
        remember(words) {
            UnknownLabels(
                words.text(LexKeys.CHAT_UNKNOWN),
                words.text(LexKeys.LIVE_BLOCK),
                words.text(LexKeys.LIVE_ADD),
            )
        }
    unknownStrip(labels, Studio.type.bodySmall.copy(color = Studio.colors.onSurfaceMedium))
}
