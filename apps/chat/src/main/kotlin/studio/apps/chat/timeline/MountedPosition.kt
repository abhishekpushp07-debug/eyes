package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.flow.first
import studio.engine.session.Intent
import studio.engine.session.ScrollAnchor
import studio.ui.phone.shell.onThreadDeparture

private const val BOTTOM = 0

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
        route.openedFromNotice && divider == null -> LaunchedEffect(this) { state.requestScrollToItem(BOTTOM) }
        restored == null -> openAtUnread(divider?.first, rows, state)
        else -> LaunchedEffect(this) { state.scrollToItem(restored.index, restored.offsetPx) }
    }
    if (playback != null) {
        onThreadDeparture(route.threadId, ::persist)
        // A Back preview never starts. Stopping a real page disposes its observer and flushes the held row.
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        if (lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.STARTED)) {
            saveTimelineAnchor(state, ::persist)
            saveRevealedPosition()
        }
    }
}

// requestScrollToItem can move the list without ever starting a scroll gesture.
@Composable
private fun ConversationVisit.saveRevealedPosition() {
    val access = LocalEarlierAccess.current ?: return
    val before = access.beforeReveal ?: return
    if (before.first !== state) return
    LaunchedEffect(this, access, before) {
        snapshotFlow { state.layoutInfo }.first { it !== before.second }
        if (access.beforeReveal !== before) return@LaunchedEffect
        access.beforeReveal = null
        if (access.owns(route.threadId) && !state.isScrollInProgress) persist()
    }
}

private fun ConversationVisit.restoreIn(rows: Timeline<*>): TimelinePosition? {
    val owner = playback ?: return null
    val frame = owner.session.state.value
    if (!owner.owns(frame) || route.at != null || route.openedFromNotice) return null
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
    val anchor = TimelineAnchor.fromViewport(key, row.index, (edge - row.offset).coerceAtLeast(BOTTOM))
    val position = anchor?.let { ScrollAnchor(it.key.toInt(), it.offsetPx) }
    if (position == frame.viewState.scroll[route.threadId]) return
    owner.session.intent(Intent.Scroll(route.threadId, position, frame.playback, row.size))
}
