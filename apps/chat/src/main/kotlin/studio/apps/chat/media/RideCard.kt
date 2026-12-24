package studio.apps.chat.media

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

internal data class RideStatus(
    val sequence: Long,
    val time: String,
    val status: String,
)

internal data class RideCard(
    val current: RideStatus,
    val earlier: PersistentList<RideStatus> = persistentListOf(),
)

/** Per-conversation single writer. A later share replaces the live pointer, never the old row. */
internal class RideRows(
    private val notice: (String, RideStatus) -> Unit,
) {
    private val active = mutableMapOf<String, MutableState<RideCard>>()

    fun share(
        sender: String,
        initial: RideStatus,
    ): State<RideCard>? {
        val existing = active[sender]
        if (existing != null && existing.value.current.sequence >= initial.sequence) return null
        val row = mutableStateOf(RideCard(initial))
        active[sender] = row
        return row
    }

    fun update(
        sender: String,
        next: RideStatus,
    ): Boolean {
        val row = active[sender] ?: return false
        val previous = row.value
        if (previous.current.sequence >= next.sequence) return false
        val trail = listOf(previous.current) + previous.earlier.take(KEPT_FROM_TRAIL)
        row.value = RideCard(next, trail.toPersistentList())
        notice(sender, next)
        return true
    }

    private companion object {
        const val KEPT_FROM_TRAIL = 2
    }
}
