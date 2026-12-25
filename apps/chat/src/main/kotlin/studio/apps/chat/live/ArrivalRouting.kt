package studio.apps.chat.live

import androidx.compose.runtime.Immutable
import studio.kernel.ThreadId

@Immutable
internal data class ConversationFocus(
    val visibleThread: ThreadId?,
    val coveredByViewerOrInfo: Boolean,
) {
    fun exposes(thread: ThreadId): Boolean = visibleThread == thread && !coveredByViewerOrInfo
}

/** Do not follow arrivals hidden by a viewer. Preserve the unread chip until the player returns to it. */
internal inline fun arrivalDistance(
    covered: Boolean,
    awaitingReturn: Boolean,
    distanceDp: () -> Float,
): Float = if (covered || awaitingReturn) Float.POSITIVE_INFINITY else distanceDp()
