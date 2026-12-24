package studio.apps.chat

import studio.kernel.AppId
import studio.kernel.ThreadId

internal data class ChatDestination(
    val app: AppId,
    val route: ChatRoute.Thread,
) {
    val stack: List<ChatRoute> get() = listOf(ChatRoute.List, route)
}

internal class ChatLinks(
    hosts: Map<ThreadId, AppId>,
    private val revealed: (ThreadId) -> Collection<Long>,
) {
    private val owners = hosts.toMap()

    fun route(
        threadId: ThreadId,
        seq: Long? = null,
    ): ChatDestination? {
        val app = owners[threadId] ?: return null
        val at =
            seq?.let { requested ->
                val visible = revealed(threadId)
                if (requested in visible) requested else visible.maxOrNull()
            }
        return ChatDestination(app, ChatRoute.Thread(threadId, at))
    }
}
