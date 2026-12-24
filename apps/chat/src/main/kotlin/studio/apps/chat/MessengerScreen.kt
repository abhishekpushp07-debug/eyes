package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import studio.apps.chat.info.INFO_AVATAR_DP
import studio.apps.chat.info.messengerInfo
import studio.apps.chat.list.AVATAR_DP
import studio.apps.chat.list.RowMenu
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.SearchEntry
import studio.apps.chat.list.SearchScope
import studio.apps.chat.list.SessionListStyle
import studio.apps.chat.list.pullToSearch
import studio.apps.chat.list.rowMenu
import studio.apps.chat.list.searchControl
import studio.apps.chat.list.sessionThreadList
import studio.apps.chat.live.TypingSpeaker
import studio.apps.chat.live.rememberDirectorTyping
import studio.apps.chat.thread.HEADER_AVATAR_DP
import studio.apps.chat.thread.sessionHeader
import studio.apps.chat.timeline.messengerTimeline
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadKind
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.Icon
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.shell.PageBackHandler

private const val TITLE_WEIGHT = 1f
private const val SINGLE = 1
private const val SHEET_SHARE = 0.7f

/** The kit sheet scrolls its heading and body, so child scrollers need a finite viewport. */
@Composable
internal fun chatSheetBody(content: @Composable () -> Unit) {
    val height = LocalWindowInfo.current.containerDpSize.height * SHEET_SHARE
    Box(Modifier.heightIn(max = height)) { content() }
}

@Composable
internal fun ChatPlugin.messengerScreen(
    host: AppPluginHost,
    route: ChatRoute,
) {
    val side = if (route is ChatRoute.Thread) HEADER_AVATAR_DP else AVATAR_DP
    val style = rememberChatStyle(host.title.cast, host.lex, side)
    val scroll = rememberLazyListState()
    var sheet by remember(route) { mutableStateOf<ChatRoute?>(null) }
    val local = remember(host, route) { RouteHost(host, appId) { target: ChatRoute? -> sheet = target } }
    val overlay =
        sheet?.let { target ->
            BottomSheet(host.lex.text(LexKeys.CHAT_INFO)) {
                val info = rememberChatStyle(host.title.cast, host.lex, INFO_AVATAR_DP)
                chatSheetBody { messengerInfo(host, local, target, info.row) }
            }
        }
    OverlayHost(overlay, onDismiss = { sheet = null }) {
        Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
            if (route is ChatRoute.Thread) {
                key(route.threadId) {
                    messengerThread(host, local, route, style.row, sheet != null)
                }
            } else {
                searchableList(host, local, scroll, style)
            }
        }
    }
}

@Composable
private fun ChatPlugin.searchableList(
    host: AppPluginHost,
    local: ChatHost,
    scroll: LazyListState,
    style: SessionListStyle,
) {
    val service = host.services as? ChatServices
    var requested by remember(host, local) { mutableStateOf<SearchScope?>(null) }
    val allowed = service?.canSearch(host, null) == true
    val entry =
        remember(host, local, allowed) {
            SearchEntry(allowed, { scope ->
                if (service?.canSearch(host, (scope as? SearchScope.Thread)?.thread) == true) requested = scope
            }, ChatStrings(host.lex).searchHint)
        }
    Box(Modifier.fillMaxSize()) {
        messengerList(local, scroll, style, entry)
        val scope = requested
        val thread = (scope as? SearchScope.Thread)?.thread
        if (scope != null && service?.canSearch(host, thread) == true) {
            PageBackHandler { requested = null }
            service.search?.invoke(thread) { requested = null }
        }
    }
}

@Composable
private fun ChatPlugin.messengerThread(
    host: AppPluginHost,
    local: ChatHost,
    route: ChatRoute.Thread,
    style: RowStyle,
    covered: Boolean,
) {
    val playback = host.chatPlayback()
    val kind =
        remember(host, route.threadId) {
            host.title.cast.threads
                .firstOrNull { it.id == route.threadId }
                ?.kind
        }
    val shared =
        playback?.takeIf { kind == ThreadKind.CHAT || kind == ThreadKind.GROUP }?.let {
            rememberDirectorTyping(it, route.threadId, kind == ThreadKind.GROUP, host.lex) { id ->
                host.title.cast.contacts
                    .firstOrNull { person -> person.id == id && person.kind == ContactKind.PERSON }
                    ?.let { person -> TypingSpeaker(id, person.name, person.typing) }
            }
        }
    sessionHeader(local, route.threadId, style, shared)
    messengerTimeline(host, route, covered, shared)
}

@Composable
private fun ChatPlugin.messengerList(
    host: ChatHost,
    scroll: LazyListState,
    style: SessionListStyle,
    search: SearchEntry,
) {
    val strings = remember(host) { ChatStrings(host.lex) }
    val haptic = LocalHapticPlayer.current
    val tick = Studio.haptics.tick
    val fallback = LocalHapticFeedback.current
    var menu by remember(host) { mutableStateOf<RowMenu?>(null) }
    val hold: (ThreadId) -> Unit =
        remember(host, search, haptic, fallback) {
            { id ->
                val actions = RowMenu(id, search, host.nav::push)
                actions.show { haptic?.invoke(tick) ?: fallback.performHapticFeedback(HapticFeedbackType.SegmentTick) }
                menu = actions
            }
        }
    Column(Modifier.fillMaxSize().pullToSearch(search)) {
        val title = if (kind == ChatKind.CHAT) LexKeys.CHAT_TITLE else LexKeys.CHAT_MESSAGES
        messengerListHeader(host.lex.text(title), host.lex.text(LexKeys.CHAT_SEARCH), search)
        sessionThreadList(host, scroll, style, hold)
        menu?.let { rowMenu(it, strings::option, style.row, Studio.colors.surface3) { menu = null } }
    }
}

@Composable
internal fun messengerListHeader(
    title: String,
    searchLabel: String,
    search: SearchEntry,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(TITLE_WEIGHT), style = Studio.type.title, maxLines = SINGLE)
        searchControl(search, SearchScope.All, searchLabel) {
            Icon(Icons.Search, null, tint = if (search.enabled) Studio.colors.accent else Studio.colors.onSurfaceLow)
        }
    }
}
