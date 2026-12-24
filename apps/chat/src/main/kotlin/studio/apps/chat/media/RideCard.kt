package studio.apps.chat.media

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class RideStatus(
    val sequence: Long,
    val time: String,
    val status: String,
)

internal data class RideCard(
    val current: RideStatus,
    val earlier: List<RideStatus> = emptyList(),
)

/** Per-conversation single writer. A later share replaces the live pointer, never the old row. */
internal class RideRows(
    private val notice: (String, RideStatus) -> Unit,
) {
    private val active = mutableMapOf<String, MutableStateFlow<RideCard>>()

    fun share(
        sender: String,
        initial: RideStatus,
    ): StateFlow<RideCard>? {
        val existing = active[sender]
        if (existing != null && existing.value.current.sequence >= initial.sequence) return null
        val row = MutableStateFlow(RideCard(initial))
        active[sender] = row
        return row.asStateFlow()
    }

    fun update(
        sender: String,
        next: RideStatus,
    ): Boolean {
        val row = active[sender] ?: return false
        val previous = row.value
        if (previous.current.sequence >= next.sequence) return false
        val trail = listOf(previous.current) + previous.earlier.take(KEPT_FROM_TRAIL)
        row.value = RideCard(next, trail)
        notice(sender, next)
        return true
    }

    private companion object {
        const val KEPT_FROM_TRAIL = 2
    }
}
