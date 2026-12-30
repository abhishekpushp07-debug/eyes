package studio.apps.chat.watch

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import studio.apps.chat.chatPlayback
import studio.apps.chat.composer.CHAT_TARGET_DP
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.pageOver
import studio.apps.chat.rememberControlAction
import studio.apps.chat.timeline.PillContent
import studio.apps.chat.timeline.systemPill
import studio.engine.world.Item
import studio.ui.kit.components.Pill
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPluginHost

private val LocalWatcherEntry = staticCompositionLocalOf<WatcherEntry?> { null }

/** One visit to a conversation. A row that gives one away can open it here, over the chat it stands in. */
@Stable
private class WatcherEntry(
    private val playback: ChatPlayback,
) {
    var page by mutableStateOf<WatchedPage?>(null)

    fun gives(row: Item.Pill): Boolean =
        playback.session.state.value
            .gives(row)

    fun open(
        row: Item.Pill,
        line: String,
    ): Boolean {
        val found =
            playback.session.state.value
                .takeIf(playback::owns)
                ?.watched(row.seq, line)
        page = found
        return found != null
    }
}

/** The chat and, over it, the same chat through somebody else's eyes. The chat below is told that it is covered. */
@Composable
internal fun watcherPages(
    host: AppPluginHost,
    chat: @Composable (Boolean) -> Unit,
) {
    val playback = host.chatPlayback() ?: return chat(false)
    val entry = remember(host, playback) { WatcherEntry(playback) }
    val page = entry.page
    val close = { entry.page = null }
    pageOver(close, page?.let { { watcherScreen(host, it, close) } }) {
        CompositionLocalProvider(LocalWatcherEntry provides entry) { chat(page != null) }
    }
}

/** Any other event row is drawn as ever. On the watcher's own page there is no entry, so nothing opens twice. */
@Composable
internal fun watcherPill(
    row: Item.Pill,
    line: PillContent,
) {
    val entry = LocalWatcherEntry.current
    if (entry == null || !remember(entry, row) { entry.gives(row) }) return systemPill(line)
    val open = rememberControlAction(remember(entry, row, line) { { entry.open(row, line.text) } })
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = CHAT_TARGET_DP.dp)
            .clickable(role = Role.Button) { if (!open()) return@clickable },
        contentAlignment = Alignment.Center,
    ) { Pill(line.text, Icons.ChatBubble) }
}
