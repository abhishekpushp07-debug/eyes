package studio.apps.chat

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.ThreadDef

private const val NONE = 0

/** A per-app projection of ThreadDef.host. No other app's thread can be opened through this instance. */
@Immutable
internal class ChatPlugin(
    val appId: AppId,
    val kind: ChatKind,
    hosts: Map<ThreadId, AppId>,
) {
    val threads = hosts.filterValues { it == appId }.keys.toPersistentSet()

    fun route(requested: ChatRoute): ChatRoute {
        val thread = requested.threadOrNull() ?: return ChatRoute.List
        return if (thread in threads) requested else ChatRoute.List
    }

    fun badge(unread: Map<ThreadId, Int>): Int =
        threads.sumOf { (unread[it] ?: NONE).coerceAtLeast(NONE).toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    fun badges(unread: Flow<Map<ThreadId, Int>>): Flow<Int> = unread.map(::badge).distinctUntilChanged()

    companion object {
        fun fromManifest(
            appId: AppId,
            kind: ChatKind,
            definitions: List<ThreadDef>,
        ): ChatPlugin = ChatPlugin(appId, kind, definitions.associate { it.id to it.host })
    }
}
