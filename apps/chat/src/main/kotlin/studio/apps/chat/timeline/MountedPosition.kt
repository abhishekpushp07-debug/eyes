package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import studio.engine.session.Intent
import studio.engine.session.ScrollAnchor

private const val NO_OFFSET = 0

/** Resolve a saved sequence once against the revealed prefix. Never wait for a missing key to appear. */
@Composable
internal fun <R> ConversationVisit.position(
    rows: Timeline<R>,
    jump: JumpMotion,
    reduced: Boolean,
) {
    val restored = remember(this) { restoreIn(rows) }
    when {
        route.at != null -> jumpTarget(route.at, rows, state, jump, reduced)
        restored == null -> openAtUnread(divider?.first, rows, state)
        else -> LaunchedEffect(this) { state.scrollToItem(restored.index, restored.offsetPx) }
    }
    if (playback != null) saveTimelineAnchor(state, ::persist)
}

private fun ConversationVisit.restoreIn(rows: Timeline<*>): TimelinePosition? {
    val owner = playback ?: return null
    val frame = owner.session.state.value
    if (!owner.owns(frame) || route.at != null) return null
    val anchor = frame.viewState.scroll[route.threadId] ?: return null
    return rows.resolve(TimelineAnchor(anchor.seq.toLong(), anchor.offset))
}

private fun ConversationVisit.persist() {
    val owner = playback ?: return
    val frame = owner.session.state.value
    if (!owner.owns(frame)) return
    val layout = state.layoutInfo
    val edge = visibleStart(layout)
    val row = layout.visibleItemsInfo.firstOrNull { it.offset + it.size > edge } ?: return
    val key = row.key as? Long ?: return
    if (key !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) return
    val anchor = TimelineAnchor.fromViewport(key, row.index, (edge - row.offset).coerceAtLeast(NO_OFFSET))
    val position = anchor?.let { ScrollAnchor(it.key.toInt(), it.offsetPx) }
    if (position == frame.viewState.scroll[route.threadId]) return
    owner.session.intent(Intent.Scroll(route.threadId, position, frame.playback, row.size))
}
