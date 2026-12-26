package studio.apps.chat

import androidx.compose.runtime.Immutable
import studio.kernel.ThreadId

internal enum class ChatKind { CHAT, MESSAGES }

@Immutable
internal sealed interface ChatRoute {
    data object List : ChatRoute

    @Immutable
    data class Thread(
        val threadId: ThreadId,
        val at: Long? = null,
        val openedFromNotice: Boolean = false,
    ) : ChatRoute

    data class Info(
        val threadId: ThreadId,
    ) : ChatRoute

    data class Media(
        val threadId: ThreadId,
        val seq: Long,
    ) : ChatRoute
}

internal fun ChatRoute.threadOrNull(): ThreadId? =
    when (this) {
        ChatRoute.List -> null
        is ChatRoute.Thread -> threadId
        is ChatRoute.Info -> threadId
        is ChatRoute.Media -> threadId
    }
