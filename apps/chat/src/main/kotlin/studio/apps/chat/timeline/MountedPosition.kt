package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import studio.engine.session.Intent
import studio.engine.session.ScrollAnchor

private const val ROW_START = 0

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
    val index = rows.indexOf(anchor.seq.toLong()) ?: return null
    return TimelinePosition(index, anchor.offset.coerceAtLeast(ROW_START))
}

private fun ConversationVisit.persist(
    anchor: TimelineAnchor?,
    height: Int,
) {
    val owner = playback ?: return
    val frame = owner.session.state.value
    if (!owner.owns(frame)) return
    val position = anchor?.let { ScrollAnchor(it.key.toInt(), it.offsetPx) }
    if (position == frame.viewState.scroll[route.threadId]) return
    owner.session.intent(Intent.Scroll(route.threadId, position, frame.playback, height))
}
