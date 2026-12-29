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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.apps.chat.info.INFO_AVATAR_DP
import studio.apps.chat.info.LocalInfoSave
import studio.apps.chat.info.groupSaves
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
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.live.rememberDirectorTyping
import studio.apps.chat.live.typingSpeaker
import studio.apps.chat.media.ViewerCoverage
import studio.apps.chat.thread.HEADER_AVATAR_DP
import studio.apps.chat.thread.sessionHeader
import studio.apps.chat.timeline.EarlierAccess
import studio.apps.chat.timeline.HeaderDate
import studio.apps.chat.timeline.LocalEarlierAccess
import studio.apps.chat.timeline.LocalHeaderDate
import studio.apps.chat.timeline.messengerTimeline
import studio.apps.chat.watch.watcherPages
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ThreadKind
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.Icon
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.LocalEvidenceAnchors
import studio.ui.phone.shell.LocalSearchCoverage
import studio.ui.phone.shell.PageBackHandler
import studio.ui.phone.shell.PhoneOverlayHost
import studio.ui.phone.shell.rememberPageAccess
import studio.ui.phone.shell.reportPhoneHeader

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
    val saves = (sheet as? ChatRoute.Info)?.let { groupSaves(host, it.threadId) }
    val infoSheet =
        sheet?.let { target ->
            BottomSheet(host.lex.text(LexKeys.CHAT_INFO)) {
                val info = rememberChatStyle(host.title.cast, host.lex, INFO_AVATAR_DP)
                CompositionLocalProvider(LocalInfoSave provides saves?.open) {
                    chatSheetBody { messengerInfo(host, local, target, info.row) }
                }
            }
        }
    val dismiss: () -> Unit = { if (saves?.sheet != null) saves.dismiss() else sheet = null }
    PhoneOverlayHost(saves?.sheet ?: infoSheet, dismiss) {
        Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
            if (route is ChatRoute.Thread) {
                key(route.threadId) {
                    messengerThread(host, local, route, style.row, sheet != null)
                }
            } else {
                searchablePage(host, local, null) { entry, _ ->
                    chatControls(host, route, null) { messengerList(local, scroll, style, entry) }
                }
            }
        }
    }
}

@Composable
private fun searchablePage(
    host: AppPluginHost,
    local: ChatHost,
    within: ThreadId?,
    content: @Composable (SearchEntry, Boolean) -> Unit,
) {
    val service = host.services as? ChatServices
    val allowed = service?.searchAvailable(host, within) == true
    var requested by remember(host, local, allowed) { mutableStateOf<SearchScope?>(null) }
    val entry =
        remember(host, local, allowed) {
            SearchEntry(allowed, { scope ->
                if (service?.canSearch(host, (scope as? SearchScope.Thread)?.thread) == true) requested = scope
            }, ChatStrings(host.lex).searchHint)
        }
    Box(Modifier.fillMaxSize()) {
        val scope = requested
        val thread = (scope as? SearchScope.Thread)?.thread
        val show = service?.takeIf { scope != null && it.canSearch(host, thread) }?.search
        val coverage = remember(local, scope) { ViewerCoverage() }
        content(entry, show != null && coverage.open)
        if (show != null) {
            PageBackHandler { requested = null }
            CompositionLocalProvider(LocalSearchCoverage provides { coverage.cover() }) {
                show(thread) { requested = null }
            }
        }
    }
}

@Composable
private fun ChatServices.searchAvailable(
    host: AppPluginHost,
    thread: ThreadId?,
): Boolean {
    if (search == null) return false
    val owner = playback(host)?.session ?: return false
    val changes =
        remember(host, thread) {
            owner.state.map { canSearch(host, thread) }.distinctUntilChanged()
        }
    val active by changes.collectAsStateWithLifecycle(initialValue = canSearch(host, thread))
    return active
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
            rememberDirectorTyping(
                it,
                route.threadId,
                kind == ThreadKind.GROUP,
                host.lex,
                host.title.cast::typingSpeaker,
            )
        }
    searchablePage(host, local, route.threadId) { entry, searching ->
        chatControls(host, route, playback) {
            watcherPages(host) { watching ->
                Column(Modifier.fillMaxSize()) {
                    sessionHeader(local, route.threadId, style, shared, entry)
                    messengerTimeline(host, route, covered || searching || watching, shared)
                }
            }
        }
    }
}

@Composable
private fun chatControls(
    host: AppPluginHost,
    route: ChatRoute,
    playback: ChatPlayback?,
    content: @Composable () -> Unit,
) {
    val anchors = LocalEvidenceAnchors.current
    val view = LocalView.current
    val pageAccess = rememberPageAccess()
    var thread by remember(view, pageAccess) { mutableStateOf(ThreadAccess(view, null)) }
    var access by remember(host, route, anchors, playback, pageAccess) { mutableStateOf<EarlierAccess?>(null) }
    LifecycleResumeEffect(host, route, anchors, playback, view, pageAccess) {
        // A retained action belongs to this resume only, even if no frame separates pause and return.
        var resumed = true
        val visit = ThreadAccess(view) { resumed && pageAccess?.invoke() == true }
        thread = visit
        if (route is ChatRoute.Thread && anchors != null && playback != null && pageAccess != null) {
            access =
                EarlierAccess(route.threadId, anchors) {
                    visit.available() && host.chatPlayback() === playback
                }
        }
        onPauseOrDispose {
            resumed = false
            access = null
        }
    }
    val date = remember(host, route) { mutableStateOf<HeaderDate?>(null) }
    CompositionLocalProvider(
        LocalEarlierAccess provides access,
        LocalHeaderDate provides date,
        LocalThreadAccess provides thread,
        content = content,
    )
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
    // A popup can outlive the list visit that opened it, even across an immediate Back.
    val visit = LocalThreadAccess.current
    var menu by remember(host, visit) { mutableStateOf<RowMenu?>(null) }
    val hold: (ThreadId) -> Unit =
        remember(host, visit, search, haptic, fallback) {
            { id ->
                val actions = RowMenu(id, search, host.nav::push)
                actions.show { haptic?.invoke(tick) ?: fallback.performHapticFeedback(HapticFeedbackType.SegmentTick) }
                menu = actions
            }
        }
    Column(Modifier.fillMaxSize().pullToSearch(search)) {
        val title = remember(host, appId) { listTitle(host) }
        messengerListHeader(title, host.lex.text(LexKeys.CHAT_SEARCH), search)
        sessionThreadList(host, scroll, style, hold) { id ->
            val active = menu
            if (active?.thread == id) {
                rowMenu(active, strings::option, style.row) { menu = null }
            }
        }
    }
}

private fun ChatPlugin.listTitle(host: ChatHost): String {
    val app =
        host.title.manifest.apps
            .firstOrNull { it.id == appId }
    if (app?.kind == RECORDER_KIND) return app.label
    return host.lex.text(if (kind == ChatKind.CHAT) LexKeys.CHAT_TITLE else LexKeys.CHAT_MESSAGES)
}

@Composable
internal fun messengerListHeader(
    title: String,
    searchLabel: String,
    search: SearchEntry,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .reportPhoneHeader()
            .padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(TITLE_WEIGHT), style = Studio.type.title, maxLines = SINGLE)
        searchControl(search, SearchScope.All, searchLabel) {
            Icon(Icons.Search, null, tint = if (search.enabled) Studio.colors.accent else Studio.colors.onSurfaceLow)
        }
    }
}
