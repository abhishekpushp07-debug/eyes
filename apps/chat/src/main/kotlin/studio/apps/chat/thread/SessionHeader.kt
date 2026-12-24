package studio.apps.chat.thread

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import studio.apps.chat.ChatHost
import studio.apps.chat.ChatPlugin
import studio.apps.chat.ChatRoute
import studio.apps.chat.ChatStrings
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.anonymousContacts
import studio.apps.chat.list.RowMenu
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.SearchEntry
import studio.apps.chat.list.rowMenu
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker
import studio.apps.chat.sessionAvatarStyle
import studio.apps.chat.withSkin
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons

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
            threadHeader(value, frame?.style(base) ?: base, words.header, actions) {
                host.chatOptions(thread, words, base)
            }
        }
    }
}

private const val MENU_TARGET = 48

@Composable
private fun HeaderHost.chatOptions(
    thread: ThreadId,
    words: ChatStrings,
    style: RowStyle,
) {
    var opened by remember(this, thread) { mutableStateOf(false) }
    val target = Modifier.size(MENU_TARGET.dp).clickable(role = Role.Button) { opened = true }
    Box(target, contentAlignment = Alignment.Center) {
        Icon(Icons.More, lex.text(LexKeys.CHAT_MORE), tint = style.palette.title.color)
        if (opened) {
            val menu = remember(this, thread) { RowMenu(thread, SearchEntry(false, null, words.searchHint), nav::push) }
            rowMenu(menu, words::option, style, Studio.colors.surface3) { opened = false }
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
    val data = remember(this, thread) { mutableStateOf<HeaderState?>(null) }
    val enabled = LocalChatSkin.current.typing && thread.kind.indicator()
    LaunchedEffect(this, lifecycle, thread, typing, enabled) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val cursor = HeaderProjection(thread, title.cast)
            val context = OpContext.InThread(thread.id)
            var source: ContactId? = null
            try {
                session.header(thread.id).collect { (timeline, presence) ->
                    data.value = cursor.project(timeline.items, presence)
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
