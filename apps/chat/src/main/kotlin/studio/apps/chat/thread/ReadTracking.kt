package studio.apps.chat.thread

import androidx.compose.runtime.Immutable
import studio.kernel.ThreadId

private const val FIRST_LIVE = 0L
private const val CENTER = 0.5f
private const val THIRD = 1f / 3f
private const val BOTTOM = 1f

internal data class ReadAnchor(
    val seq: Long,
    val fraction: Float,
)

@Immutable
internal data class UnreadDivider(
    val first: Long,
    val count: Int,
)

internal data class DisplayBatch(
    val thread: ThreadId,
    val visible: Set<Long>,
    val focused: Boolean,
    val nowMs: Long,
)

/** One instance per visit. The host applies its shared read-dwell policy to each display batch. */
internal class ReadTracking(
    private val thread: ThreadId,
    revealed: List<Long>,
    unread: Set<Long>,
    requested: Long?,
    allUnreadFit: Boolean,
) {
    private val items = revealed.toSet()
    private val visibleUnread = items.filter { it >= FIRST_LIVE && it in unread }
    private val requestedRow = requested?.takeIf { it in items }
    private var highlight = requestedRow
    val divider = visibleUnread.firstOrNull()?.let { UnreadDivider(it, visibleUnread.size) }
    val anchor: ReadAnchor? =
        when {
            requestedRow != null -> ReadAnchor(requestedRow, CENTER)
            divider != null && !allUnreadFit -> ReadAnchor(divider.first, THIRD)
            else -> items.lastOrNull()?.let { ReadAnchor(it, BOTTOM) }
        }

    fun takeHighlight(): Long? = highlight.also { highlight = null }

    fun report(
        batch: DisplayBatch,
        observe: (DisplayBatch) -> Unit,
    ) {
        if (batch.thread == thread) observe(batch)
    }

    fun batch(
        displayed: Set<Long>,
        focused: Boolean,
        nowMs: Long,
        latestRevealed: Set<Long> = items,
    ): DisplayBatch {
        val shown =
            if (focused) {
                displayed.filterTo(linkedSetOf()) { it >= FIRST_LIVE && it in latestRevealed }
            } else {
                emptySet()
            }
        return DisplayBatch(thread, shown, focused, nowMs)
    }
}
