package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import studio.apps.chat.list.ThreadRowData

private const val CHAT_RADIUS = 16
private const val SMS_RADIUS = 10

internal enum class HeaderStyle { CHAT, MESSAGES }

internal enum class AccentRole { CHAT, MESSAGES }

@Immutable
internal data class Skin(
    val header: HeaderStyle,
    val radiusDp: Int,
    val accent: AccentRole,
    val presenceAndReceipts: Boolean,
    val prefix: String,
) {
    val ticks: Boolean get() = presenceAndReceipts
    val online: Boolean get() = presenceAndReceipts
    val typing: Boolean get() = presenceAndReceipts

    fun row(data: ThreadRowData): ThreadRowData = if (ticks) data else data.copy(receipt = null)

    companion object {
        fun forKind(kind: ChatKind): Skin =
            when (kind) {
                ChatKind.CHAT -> Skin(HeaderStyle.CHAT, CHAT_RADIUS, AccentRole.CHAT, true, "chat")
                ChatKind.MESSAGES -> Skin(HeaderStyle.MESSAGES, SMS_RADIUS, AccentRole.MESSAGES, false, "messages")
            }
    }
}

internal val LocalChatSkin = staticCompositionLocalOf { Skin.forKind(ChatKind.CHAT) }

@Composable
internal fun ChatPlugin.withSkin(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalChatSkin provides Skin.forKind(kind), content = content)
}
