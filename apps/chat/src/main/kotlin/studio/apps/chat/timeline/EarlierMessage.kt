package studio.apps.chat.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.apps.chat.chatPlayback
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.rememberControlAction
import studio.engine.query.earlierMessageGrant
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.evidenceSource
import studio.ui.phone.shell.PhoneOverlayHost
import studio.engine.query.Timeline as Frame

private const val TOUCH_TARGET = 48

internal fun Frame.canShowEarlier(covered: Boolean): Boolean {
    if (covered || typing != null) return false
    val last = items.lastOrNull()
    return last == null || last is Item.Narration || last is Item.PlayerAction
}

/** A manual offer in a preexisting chat without messages has no authored body, sender, timestamp or row index. */
@Composable
internal fun earlierMessage(
    host: AppPluginHost,
    thread: ThreadId,
) {
    val playback = host.chatPlayback() ?: return
    val owner = playback.session
    val observed = owner.state.collectAsStateWithLifecycle().value
    if (!playback.owns(observed)) return
    val grant = observed.earlierMessageGrant(thread) ?: return
    // Scroll and read marks publish another session frame without changing what was revealed.
    val source = observed.view
    key(playback, source, thread, grant) {
        var empty by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            val prior = owner.history(thread).any { it.history || it.item is Item.Bubble }
            empty = !prior && owner.state.value.view === source
        }
        if (empty) {
            earlierMenu(thread, host.lex) {
                val frame = owner.state.value
                if (host.isCurrent(playback, frame) && frame.view === source &&
                    frame.earlierMessageGrant(thread) == grant
                ) {
                    owner.playFrom(frame, Input.PinIt(grant)) { _, _ -> }
                }
            }
        }
    }
}

private fun AppPluginHost.isCurrent(
    playback: ChatPlayback,
    frame: SessionState,
): Boolean = chatPlayback() === playback && playback.owns(frame)

@Composable
private fun earlierMenu(
    thread: ThreadId,
    lex: Lexicon,
    commit: () -> Unit,
) {
    var selected by remember { mutableStateOf(false) }
    val title = lex.text(LexKeys.CHAT_EARLIER_MESSAGE)
    val save = lex.text(LexKeys.EVIDENCE_SAVE)
    val menu =
        if (selected) {
            BottomSheet(title) {
                val confirm =
                    rememberControlAction {
                        if (!selected) return@rememberControlAction false
                        selected = false
                        commit()
                        true
                    }
                // A retained accessibility press must retire before it can touch a detached clickable node.
                PrimaryButton(
                    save,
                    { if (!confirm()) return@PrimaryButton },
                    Modifier.semantics { onClick(action = confirm) },
                )
            }
        } else {
            null
        }
    PhoneOverlayHost(menu, { selected = false }) {
        earlierSource(thread, title, save) { selected = true }
    }
}

@Composable
private fun earlierSource(
    thread: ThreadId,
    title: String,
    save: String,
    open: () -> Unit,
) {
    Box(Modifier.fillMaxSize().padding(Studio.dimens.space12), contentAlignment = Alignment.TopCenter) {
        val action =
            Modifier
                .clip(Studio.shapes.card)
                .background(Studio.colors.pill)
                .evidenceSource(thread)
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = save,
                    onClick = open,
                    onLongClickLabel = save,
                    onLongClick = open,
                ).defaultMinSize(minHeight = TOUCH_TARGET.dp)
                .padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space8)
        Box(action, contentAlignment = Alignment.Center) {
            Text(title, style = Studio.type.body, color = Studio.colors.onSurfaceHigh)
        }
    }
}
