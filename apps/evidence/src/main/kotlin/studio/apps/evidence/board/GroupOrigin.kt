package studio.apps.evidence.board

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import studio.engine.query.selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.VisibleInfo
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.phone.shell.PageBackHandler

/** A source can cover the detail before Compose retires the detail's buttons. */
internal typealias DetailContent = @Composable (source: ((PinSource) -> Unit)?, showing: () -> Boolean) -> Unit

/** The grant names a group page. Only a player's own bookmark can name a row on that page. */
private data class GroupAddress(
    val thread: ThreadId,
    val row: String?,
)

@Stable
internal class GroupSources(
    private val owner: TitleSession,
    private val show: @Composable (VisibleInfo, String?) -> Unit,
) {
    private val playback = owner.state.value.playback

    private fun locate(
        frame: SessionState,
        pin: HeldPin,
    ): GroupAddress? {
        if (frame.playback != playback || frame.status != SessionStatus.PLAYING) return null
        if (frame.director.locked || frame.director.gate != null) return null
        if (!pin.player) {
            val group = frame.pinArrival(PinId(pin.key))?.group ?: return null
            return GroupAddress(group, null)
        }
        val saved = owner.savedInfo(frame).singleOrNull { it.first.key == pin.key } ?: return null
        return GroupAddress(saved.first.thread, saved.first.row)
    }

    @Composable
    fun Detail(
        pin: HeldPin,
        content: DetailContent,
    ) {
        val frame = owner.state.collectAsState().value
        val target = remember(frame, pin.key) { locate(frame, pin) } ?: return content(null) { true }
        // The story goes on behind the page he reads, and that does not close it.
        var opened by remember(target) { mutableStateOf(false) }
        if (!opened) {
            val open: (PinSource) -> Unit = { if (owner.state.value === frame) opened = true }
            content(open) { !opened }
            return
        }
        val pages = remember(target.thread) { owner.selectors.groupInfo(target.thread) }
        val page by pages.collectAsState(initial = null)
        val close = { opened = false }
        PageBackHandler(close)
        Column(Modifier.fillMaxSize()) {
            QuietButton(Studio.lexicon.text(LexKeys.CHAT_BACK), close)
            Column(Modifier.verticalScroll(rememberScrollState())) {
                page?.takeIf { owner.state.value === frame }?.let { show(it, target.row) }
            }
        }
    }
}

@Composable
internal fun GroupOrigin(
    pin: HeldPin,
    bookmarks: EvidenceBookmarks?,
    content: DetailContent,
) {
    val groups = bookmarks?.groups
    if (groups == null || pin.source.thread != null) {
        content(null) { true }
    } else {
        groups.Detail(pin, content)
    }
}
