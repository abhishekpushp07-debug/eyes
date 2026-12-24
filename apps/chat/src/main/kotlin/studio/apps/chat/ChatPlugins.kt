package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.apps.chat.composer.LocalInventory
import studio.apps.chat.proof.LocalSubmittedProofs
import studio.engine.query.incomingMessages
import studio.engine.session.SessionState
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.pack.TitlePack
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute

private const val NONE = 0

/** The registry is keyed by kind. Ownership and badge membership come from the loaded title. */
public object ChatPlugins {
    public val chat: AppPlugin = Messenger(ChatKind.CHAT, null)
    public val messages: AppPlugin = Messenger(ChatKind.MESSAGES, null)

    public fun forTitle(title: TitlePack): List<AppPlugin> = ChatKind.entries.map { Messenger(it, title) }
}

private class Messenger(
    private val skin: ChatKind,
    title: TitlePack?,
) : AppPlugin {
    override val kind: String = skin.name.lowercase()
    override val defaultIcon: ImageVector get() = if (skin == ChatKind.CHAT) Icons.Phone else Icons.Send
    override val labelKey: String = if (skin == ChatKind.CHAT) LexKeys.CHAT_TITLE else LexKeys.CHAT_MESSAGES
    private val owners =
        title
            ?.manifest
            ?.apps
            .orEmpty()
            .filter { it.kind == kind }
            .mapTo(hashSetOf()) { it.id }
    private val threads: Set<ThreadId> =
        title
            ?.cast
            ?.threads
            .orEmpty()
            .filter { it.host in owners }
            .mapTo(hashSetOf()) { it.id }

    override fun badge(state: SessionState): Int {
        if (threads.isEmpty()) return NONE
        val messages = state.view.incomingMessages()
        return threads.sumOf { id ->
            val rows = messages[id].orEmpty()
            val seen = state.readThrough[id] ?: return@sumOf rows.size
            val index = rows.binarySearch(seen)
            rows.size - if (index < NONE) index.inv() else index.inc()
        }
    }

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        val app =
            host.title.manifest.apps
                .singleOrNull { it.id == route.app && it.kind == kind } ?: return
        key(host, app.id) {
            val plugin = remember { ChatPlugin.fromManifest(app.id, skin, host.title.cast.threads) }
            val target = route.thread?.let { ChatRoute.Thread(it, route.at) } ?: ChatRoute.List
            val inventory =
                if (target is ChatRoute.Thread && (host.services as? ChatServices)?.proof != null) {
                    host.session.pins.collectAsStateWithLifecycle(initialValue = null)
                } else {
                    null
                }
            val replies = if (inventory == null) null else host.chatPlayback()?.submitted
            CompositionLocalProvider(LocalInventory provides inventory, LocalSubmittedProofs provides replies) {
                plugin.withSkin { plugin.messengerScreen(host, plugin.route(target)) }
            }
        }
    }
}
