package studio.apps.chat.info

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import studio.apps.chat.chatPlayback
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.live.ChatCues
import studio.apps.chat.live.ChatEvent
import studio.apps.chat.live.rememberChatCues
import studio.engine.query.infoGrant
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.ThreadKind
import studio.script.model.ir.VisibleInfo
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.AppPluginHost
import studio.script.model.ir.InfoTarget as InfoAddress

/** Provided only by the live Messenger. Embedded pages and the clock stay read-only. */
internal val LocalInfoSave = staticCompositionLocalOf<((InfoTarget) -> Unit)?> { null }

internal class GroupSaveMenu(
    val sheet: BottomSheet?,
    val open: (InfoTarget) -> Unit,
    val dismiss: () -> Unit,
)

/** Retain the parent info page's selection while its save confirmation occupies the same sheet. */
@Composable
internal fun groupSaves(
    host: AppPluginHost,
    group: ThreadId,
): GroupSaveMenu? {
    if (host.title.cast.threads
            .none { it.id == group && it.kind == ThreadKind.GROUP }
    ) {
        return null
    }
    val playback = host.chatPlayback() ?: return null
    val owner = playback.session
    val frame by owner.state.collectAsStateWithLifecycle()
    val action = remember(owner, frame.playback, group) { GroupSaveAction(owner, frame.playback, group) }
    val panel = action.sheet(frame, host, rememberCoroutineScope(), rememberChatCues(host))
    return GroupSaveMenu(panel, action::open, action::dismiss)
}

/** The asking outlives a frame: what he confirms is kept as the story stands then. */
@Stable
private class GroupSaveAction(
    private val owner: TitleSession,
    private val playback: Long,
    private val thread: ThreadId,
) {
    private var selected by mutableStateOf<InfoAddress?>(null)

    fun open(row: InfoTarget) {
        if (owner.state.value.playback == playback) selected = InfoAddress(thread, row.key)
    }

    fun dismiss() {
        selected = null
    }

    fun sheet(
        frame: SessionState,
        host: AppPluginHost,
        scope: CoroutineScope,
        cues: ChatCues,
    ): BottomSheet? {
        val request = selected ?: return null
        val granted = frame.infoGrant(request) != null
        val saving = granted || request !in frame.viewState.infoPins
        val full = !granted && saving && !host.session.canSavePin()
        val label = if (saving) LexKeys.EVIDENCE_SAVE else LexKeys.EVIDENCE_REMOVE
        return BottomSheet(host.lex.text(label)) {
            if (full) {
                Text(host.lex.text(LexKeys.EVIDENCE_LIMIT))
            } else {
                PrimaryButton(host.lex.text(LexKeys.DECISION_CONFIRM), {
                    confirm(request, saving, scope, cues)
                })
            }
        }
    }

    private fun confirm(
        request: InfoAddress,
        saving: Boolean,
        scope: CoroutineScope,
        cues: ChatCues,
    ) {
        val now = owner.state.value
        if (selected != request || now.playback != playback) return
        dismiss()
        val grant = now.infoGrant(request)
        if (grant != null) {
            owner.playFrom(now, Input.PinIt(grant)) { _, _ -> }
        } else {
            scope.launch {
                if (owner.setInfoPin(now, request, saving) && saving) cues.request(ChatEvent.PIN)
            }
        }
    }
}

/** Reuse the masked, localized page rather than storing or rebuilding private contact text. */
public fun Cast.groupInfoExcerpt(
    words: Lexicon,
    visible: VisibleInfo,
    target: InfoAddress,
): Pair<String, String>? {
    val group = threads.singleOrNull { it.id == target.thread && it.kind == ThreadKind.GROUP } ?: return null
    val label = ThreadLabel(group.id, group.kind, group.title)
    val page = groupProjection(words)?.render(label, visible, emptySet()) ?: return null
    val row = InfoTarget(target.row)
    val text =
        when (row) {
            page.targets?.creation -> {
                page.creation
            }

            page.targets?.description -> {
                page.description
            }

            else -> {
                page.sections
                    .flatMap { it.rows }
                    .singleOrNull { it.bookmark == row }
                    ?.excerpt()
            }
        }
    return text?.takeIf { it.isNotBlank() }?.let { group.title to it }
}

private fun InfoLine.excerpt(): String = (listOf(text) + details).joinToString("\n")
