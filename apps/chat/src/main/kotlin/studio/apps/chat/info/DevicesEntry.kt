package studio.apps.chat.info

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import studio.apps.chat.ChatKind
import studio.apps.chat.ChatPlugin
import studio.apps.chat.ChatServices
import studio.apps.chat.chatPlayback
import studio.apps.chat.composer.CHAT_TARGET_DP
import studio.apps.chat.pageOver
import studio.script.model.words.P53Words
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.shell.PhoneOverlayHost

private val LocalListMenu = staticCompositionLocalOf<ListMenu?> { null }

@Stable
private class ListMenu(
    val label: String,
) {
    var open by mutableStateOf(false)
    var devices by mutableStateOf(false)
}

/** The list of chats and, over it, the page of devices. A title that names no device has no menu here at all. */
@Composable
internal fun ChatPlugin.devicesEntry(
    host: AppPluginHost,
    list: @Composable () -> Unit,
) {
    val playback = host.chatPlayback()
    if (playback == null || !names(host)) return list()
    val menu = remember(host, playback) { ListMenu(host.lex.text(P53Words.LIST_OPTIONS)) }
    val sheet =
        BottomSheet(menu.label) {
            entry(host.lex.text(P53Words.DEVICES)) {
                menu.open = false
                menu.devices = true
            }
        }
    val close = { menu.devices = false }
    PhoneOverlayHost(sheet.takeIf { menu.open }, { menu.open = false }) {
        pageOver(close, if (menu.devices) ({ devicesScreen(host, playback, close) }) else null) {
            CompositionLocalProvider(LocalListMenu provides menu, content = list)
        }
    }
}

/** The account belongs to the chats. Text messages and recordings have none. */
private fun ChatPlugin.names(host: AppPluginHost): Boolean {
    val app =
        host.title.manifest.apps
            .firstOrNull { it.id == appId }
            ?.kind
    return app == ChatKind.CHAT.name.lowercase() && (host.services as? ChatServices)?.namesDevices == true
}

/** Three dots at the end of the list's header, where there is something behind them. */
@Composable
internal fun listMenu() {
    val menu = LocalListMenu.current ?: return
    Box(
        Modifier.size(CHAT_TARGET_DP.dp).clickable(role = Role.Button) { menu.open = true },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.More, menu.label) }
}

@Composable
private fun entry(
    text: String,
    open: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = CHAT_TARGET_DP.dp)
            .clickable(role = Role.Button, onClick = open)
            .padding(vertical = Studio.dimens.space12),
        contentAlignment = Alignment.CenterStart,
    ) { Text(text, style = Studio.type.body) }
}
