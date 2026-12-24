package studio.apps.chat.list

import studio.kernel.ThreadId

internal sealed interface SearchScope {
    data object All : SearchScope

    data class Thread(
        val thread: ThreadId,
    ) : SearchScope
}

internal class SearchEntry(
    private val allowed: Boolean,
    private val request: ((SearchScope) -> Unit)?,
    private val hint: String,
) {
    val enabled: Boolean get() = allowed && request != null

    fun description(label: String): String = if (enabled) label else hint

    fun open(scope: SearchScope): Boolean {
        if (!allowed || request == null) return false
        request.invoke(scope)
        return true
    }
}
