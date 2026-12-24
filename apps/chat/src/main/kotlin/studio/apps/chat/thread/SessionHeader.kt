package studio.apps.chat.thread

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import studio.apps.chat.ChatHost
import studio.apps.chat.ChatPlugin
import studio.apps.chat.ChatRoute
import studio.apps.chat.ChatStrings
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.anonymousContacts
import studio.apps.chat.list.RowStyle
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker
import studio.apps.chat.proof.PatiencePips
import studio.apps.chat.sessionAvatarStyle
import studio.apps.chat.withSkin
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

private typealias HeaderHost = ChatHost

/** A shared typing source lets the conversation reuse its existing indicator and group wording. */
@Composable
internal fun ChatPlugin.sessionHeader(
    host: HeaderHost,
    thread: ThreadId,
    style: RowStyle,
    shared: TypingPresence? = null,
) {
    if (thread !in threads) return
    val definition =
        remember(host, thread) {
            host.title.cast.threads
                .firstOrNull { it.id == thread && it.host == appId }
        } ?: return
    withSkin {
        val group = definition.kind == ThreadKind.GROUP
        val typing = remember(host, thread, shared) { shared ?: TypingPresence(thread, group, host.lex) }
        val data by host.headerData(definition, typing.takeIf { shared == null })
        val visible = data
        if (visible != null) {
            val anonymous = remember(host) { host.title.cast.anonymousContacts() }
            val kind = visible.label.kind
            val words = remember(host) { ChatStrings(host.lex) }
            val actions = remember(host, thread) { host.headerActions(thread) }
            val base =
                remember(this, words, style, kind) {
                    words.headerStyle(sessionAvatarStyle(host, style), kind)
                }
            val frame = if (kind.indicator() && LocalChatSkin.current.typing) typing.visibleFrame(anonymous) else null
            val value = rememberUpdatedState(frame?.header(visible) ?: visible)
            val pips = host.proofPips(definition)
            threadHeader(value, frame?.style(base) ?: base, words.header, actions, pips)
        }
    }
}

private fun ThreadKind.indicator(): Boolean = this == ThreadKind.CHAT || this == ThreadKind.GROUP

@Composable
private fun HeaderHost.headerData(
    thread: ThreadDef,
    typing: TypingPresence?,
): State<HeaderState?> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val cursor = remember(this, thread) { HeaderProjection(thread, title.cast) }
    val data =
        remember(cursor) {
            mutableStateOf(cursor.project(session.currentConversation(thread.id).timeline.items))
        }
    val enabled = LocalChatSkin.current.typing && thread.kind.indicator()
    LaunchedEffect(this, lifecycle, thread, typing, enabled) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val context = OpContext.InThread(thread.id)
            var source: ContactId? = null
            try {
                session.timeline(context).collect { timeline ->
                    data.value = cursor.project(timeline.items)
                    val contact = timeline.typing?.takeIf { it.context == context }?.contact
                    if (typing != null && enabled && source != contact) {
                        source = contact
                        val speaker =
                            title.cast.contacts.firstOrNull {
                                it.id == contact &&
                                    it.kind != ContactKind.UNKNOWN_NUMBER
                            }
                        val visible = speaker?.let { TypingSpeaker(it.id, it.name, it.typing) }
                        typing.update(thread.id, listOfNotNull(visible), true)
                    }
                }
            } finally {
                typing?.update(thread.id, emptyList(), false)
            }
        }
    }
    return data
}

private fun ChatStrings.headerStyle(
    style: RowStyle,
    kind: ThreadKind,
): RowStyle {
    val base = RowStyle(style.palette, style.avatar, typing, style.describe, style.shape)
    return kinds.style(kind, base, base.palette.accent)
}

private fun HeaderHost.headerActions(thread: ThreadId): HeaderActions =
    HeaderActions(
        lex.text(LexKeys.CHAT_BACK),
        nav::back,
        { nav.push(ChatRoute.Info(thread)) },
        lex.text(LexKeys.CHAT_CALL_DISABLED),
        lex.text(LexKeys.CHAT_VIDEO_DISABLED),
    )

@Composable
private fun HeaderHost.proofPips(definition: ThreadDef): PatiencePips? {
    if (definition.kind == ThreadKind.ARCHIVE) return null
    val thread = definition.id
    val prompt by session.interaction.collectAsStateWithLifecycle(initialValue = null)
    val active = prompt ?: return null
    if (active.present != Presentation.PROOF || active.anchor?.thread != thread) return null
    val remaining = active.patienceLeft ?: return null
    val manifest = title.manifest
    return PatiencePips.project(manifest.proof.patience, remaining, hidden = !manifest.showPatience, open = true)
}
