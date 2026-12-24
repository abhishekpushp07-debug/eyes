package studio.apps.chat.list

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import studio.kernel.ThreadId

@Immutable
internal sealed interface SearchScope {
    data object All : SearchScope

    data class Thread(
        val thread: ThreadId,
    ) : SearchScope
}

@Stable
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
