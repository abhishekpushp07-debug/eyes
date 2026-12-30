package studio.apps.chat.thread

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import studio.apps.chat.ChatHost
import studio.apps.chat.ChatPlugin
import studio.apps.chat.ChatRoute
import studio.apps.chat.ChatStrings
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.LocalThreadAccess
import studio.apps.chat.PressBounds
import studio.apps.chat.PlayedHost
import studio.apps.chat.anonymousContacts
import studio.apps.chat.list.RowMenu
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.SearchEntry
import studio.apps.chat.list.rowMenu
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.typingSpeaker
import studio.apps.chat.proof.PatiencePips
import studio.apps.chat.rememberControlAction
import studio.apps.chat.sessionAvatarStyle
import studio.apps.chat.timeline.LocalEarlierAccess
import studio.apps.chat.withSkin
import studio.engine.director.Typing
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Presentation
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
    search: SearchEntry? = null,
) {
    if (thread !in threads) return
    val definition =
        remember(host, thread) {
            host.title.cast.threads
                .firstOrNull { it.id == thread && it.host == appId }
        } ?: return
    liveHeader(host, definition, style, shared) { value, look, words ->
        val actions = remember(host, thread) { host.headerActions(thread) }
        val pips = host.proofPips(definition)
        val call = host.callTo(definition, value.value.label.title)
        CompositionLocalProvider(LocalSign provides host.shownSign(thread), LocalHeaderCall provides call) {
            actions.threadHeader(value, look, words.header, pips) { host.chatOptions(thread, words, look, search) }
        }
    }
}

/** What stands in the header of a conversation at this moment, for whoever draws it. */
@Composable
internal fun ChatPlugin.liveHeader(
    host: HeaderHost,
    definition: ThreadDef,
    style: RowStyle,
    shared: TypingPresence? = null,
    content: @Composable (State<HeaderState>, RowStyle, ChatStrings) -> Unit,
) {
    val thread = definition.id
    withSkin {
        val group = definition.kind == ThreadKind.GROUP
        val typing = remember(host, thread, shared) { shared ?: TypingPresence(thread, group, host.lex) }
        val data by host.headerData(definition, typing.takeIf { shared == null })
        val visible = data
        if (visible != null) {
            val anonymous = remember(host) { host.title.cast.anonymousContacts() }
            val kind = visible.label.kind
            val words = remember(host) { ChatStrings(host.lex) }
            val base =
                remember(this, words, style, kind) {
                    words.headerStyle(sessionAvatarStyle(host, style), kind)
                }
            val frame = if (kind.indicator() && LocalChatSkin.current.typing) typing.visibleFrame(anonymous) else null
            val value = rememberUpdatedState(frame?.header(visible) ?: visible)
            content(value, frame?.style(base) ?: base, words)
        }
    }
}

private const val MENU_TARGET = 48

@Composable
private fun HeaderHost.chatOptions(
    thread: ThreadId,
    words: ChatStrings,
    style: RowStyle,
    search: SearchEntry?,
) {
    val press = remember(this, thread, LocalThreadAccess.current) { PressBounds(mutableStateOf(null)) }
    var opened by remember(press) { mutableStateOf(false) }
    val routes = LocalEarlierAccess.current?.photos
    val interval = routes?.interval
    val issued = press.token
    val open =
        rememberControlAction {
            if (issued == null || issued !== press.token || !press.visible()) return@rememberControlAction false
            if (routes?.owns(press, interval) == false) return@rememberControlAction false
            opened = true
            true
        }
    val target =
        Modifier
            .size(MENU_TARGET.dp)
            .semantics { onClick(action = open) }
            .clickable(role = Role.Button) { if (!press.accepts() || !open()) return@clickable }
    val more = routes?.more(target, press) ?: target.then(press.modifier)
    Box(more, contentAlignment = Alignment.Center) {
        Icon(Icons.More, lex.text(LexKeys.CHAT_MORE), tint = style.palette.title.color)
        if (opened) {
            val menu =
                remember(this, thread, search) {
                    RowMenu(thread, search ?: SearchEntry(false, null, words.searchHint), nav::push)
                }
            rowMenu(menu, words::option, style) { opened = false }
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
            // Whether he is online stands there from the first frame on, like his name.
            val presence = (this as? PlayedHost)?.playback?.run { session.state.value.director.presence[thread.id] }
            val items = session.currentConversation(thread.id).timeline.items
            mutableStateOf(cursor.project(items, presence, open = true))
        }
    val enabled = LocalChatSkin.current.typing && thread.kind.indicator()
    LaunchedEffect(this, lifecycle, thread, typing, enabled) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var source: Typing? = null
            try {
                session.header(thread.id).collect { (timeline, presence) ->
                    data.value = cursor.project(timeline.items, presence, open = true)
                    if (typing != null && enabled && source != timeline.typing) {
                        source = timeline.typing
                        typing.update(source, title.cast::typingSpeaker)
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
