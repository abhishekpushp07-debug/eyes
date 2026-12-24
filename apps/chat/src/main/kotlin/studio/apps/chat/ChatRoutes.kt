package studio.apps.chat

import studio.kernel.ThreadId

internal enum class ChatKind { CHAT, MESSAGES }

internal sealed interface ChatRoute {
    data object List : ChatRoute

    data class Thread(
        val threadId: ThreadId,
        val at: Long? = null,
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
