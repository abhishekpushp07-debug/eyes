package studio.apps.chat.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CoroutineScope
import studio.apps.chat.ChatHost
import studio.apps.chat.ChatPlugin
import studio.apps.chat.ChatRoute
import studio.apps.chat.ChatStrings
import studio.apps.chat.RouteHost
import studio.apps.chat.anonymousContacts
import studio.apps.chat.chatContent
import studio.apps.chat.rememberControlAction
import studio.apps.chat.sessionAvatarStyle
import studio.engine.query.ConversationRow
import studio.engine.query.InteractionView
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.ui.kit.tokens.Dimens
import studio.ui.phone.plugin.LocalEvidenceAnchors
import studio.ui.phone.plugin.isAnonymousNumber
import studio.ui.phone.shell.rememberPageAccess

private const val NO_DOCK = 0

@Stable
internal class SessionListStyle(
    val row: RowStyle,
    val messagesAccent: Color,
    val motion: ListMotion,
)

private class ListPage(
    plugin: ChatPlugin,
    val strings: ChatStrings,
    host: ChatHost,
) {
    private val cast = host.title.cast
    private val anonymous = cast.anonymousContacts()
    private val hidden = cast.threads.filter { it.isAnonymousNumber(anonymous) }.mapTo(mutableSetOf()) { it.id }

    val dockLeft = host.title.manifest.phone.evidenceDockLeft
    val cells = ConversationCells(plugin, strings.kinds, hidden, (host as? RouteHost)?.mentions)
    val published = mutableStateOf(false)
    var interactive = false

    suspend fun collect(
        source: ChatHost,
        threads: Set<ThreadId>,
    ) {
        try {
            val earlier = source.earlierPreviews(threads)
            source.session.conversationRows.collect { rows ->
                cells.update(earlier.merge(rows.map(cast::shown)))
                published.value = true
                interactive = true
            }
        } finally {
            // Keep the laid-out rows for scroll restoration, but retire their actions.
            interactive = false
        }
    }
}

/** The engine sends the names of the script. This phone may have saved others, and then the first stay as aliases. */
private fun Cast.shown(entry: ConversationRow): ConversationRow {
    val title = threads.find { it.id == entry.row.id }?.title ?: entry.row.title
    val sender = contacts.find { entry.sender in it.aliases }?.name ?: entry.sender
    return entry.copy(row = entry.row.copy(title = title), sender = sender)
}

/** A row tap stays on the same app stack. */
@Composable
internal fun ChatPlugin.sessionThreadList(
    host: ChatHost,
    scroll: LazyListState,
    style: SessionListStyle,
    menu: ((ThreadId) -> Unit)? = null,
    popup: @Composable (ThreadId) -> Unit = {},
) {
    chatContent(
        host,
        ChatRoute.List,
        selectors = { source, _ -> ListPage(this, ChatStrings(source.lex), source) },
    ) { source, _, page ->
        val owner = LocalLifecycleOwner.current
        LaunchedEffect(owner, source, page) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                page.collect(source, threads)
            }
        }
        val ui = rememberCoroutineScope()
        val prompt =
            source.session.interaction
                .collectAsStateWithLifecycle(initialValue = null)
                .value
        val access = rememberPageAccess()
        val visit = (source as? RouteHost)?.listVisit
        // A committed prompt may finish after a pause. Keep the visit that accepted the tap.
        val current =
            rememberControlAction {
                access?.invoke() == true && (source !is RouteHost || source.listVisit === visit)
            }
        val actions =
            remember(source, page, menu, prompt, ui, current) {
                page.rowActions(source, menu, prompt, ui, current)
            }
        val listStyle =
            remember(this, source, style) {
                SessionListStyle(sessionAvatarStyle(source, style.row), style.messagesAccent, style.motion)
            }
        // Measuring an empty placeholder resets the previous route's saved key and offset.
        if (page.published.value) page.content(scroll, listStyle, actions, popup)
    }
}

private fun ListPage.rowActions(
    source: ChatHost,
    menu: ((ThreadId) -> Unit)?,
    prompt: InteractionView?,
    ui: CoroutineScope,
    currentVisit: () -> Boolean,
): RowActions {
    val active = { interactive && currentVisit() && (source !is RouteHost || source.acceptsRow(ui)) }
    return RowActions(
        open = { id ->
            if (source is RouteHost) {
                source.openThread(id, prompt, ui, active)
            } else {
                source.nav.push(ChatRoute.Thread(id))
            }
        },
        menu = menu,
        active = active,
    )
}

@Composable
private fun ListPage.content(
    scroll: LazyListState,
    style: SessionListStyle,
    actions: RowActions,
    popup: @Composable (ThreadId) -> Unit,
) {
    val base =
        remember(style.row, strings) {
            RowStyle(style.row.palette, style.row.avatar, strings.typing, strings::row)
        }
    val known = remember(cells) { cells.order.value.mapTo(mutableSetOf()) { it.id } }
    val width = LocalEvidenceAnchors.current?.dockWidthPx ?: NO_DOCK
    val inset = with(LocalDensity.current) { width.toDp() } + Dimens.space8
    val padding =
        when {
            width == NO_DOCK -> LocalRowPadding.current
            dockLeft -> PaddingValues(start = inset, end = Dimens.space16)
            else -> PaddingValues(start = Dimens.space16, end = inset)
        }
    CompositionLocalProvider(
        LocalRowPadding provides padding,
        LocalBadgeEffect provides { count -> style.motion.badge(count) },
    ) {
        threadList(cells.order, scroll, movement = style.motion.movement) { data, typing, placement ->
            val row =
                remember(base, data.label.kind, style.messagesAccent) {
                    strings.kinds.style(data.label.kind, base, style.messagesAccent)
                }
            val id = data.label.id
            val arriving = remember(known, id) { id !in known }
            if (arriving) SideEffect { known += id }
            val visit = remember(id) { mutableStateOf<Any?>(null) }
            Box(placement.then(style.motion.appear(arriving)).then(RowPlacement(visit))) {
                threadRow(data, typing, row, actions.forRow(id, scroll, visit))
                popup(id)
            }
        }
    }
}

// A retained row can outlive its placement, even while the list itself is still active.
@Composable
private fun RowActions.forRow(
    id: ThreadId,
    scroll: LazyListState,
    visit: State<Any?>,
): RowActions {
    val interval = visit.value
    val visible = remember(scroll, id) { derivedStateOf { scroll.shows(id) } }
    val current =
        key(visible.value) {
            rememberControlAction {
                interval != null && interval === visit.value && active() && visible.value
            }
        }
    return remember(this, current) { RowActions(open, menu, current) }
}

private fun LazyListState.shows(id: ThreadId): Boolean {
    val layout = layoutInfo
    return layout.visibleItemsInfo.any {
        it.key == id.value && it.offset < layout.viewportEndOffset && it.offset + it.size > layout.viewportStartOffset
    }
}

// A cached list can retain all its visible keys while an ancestor stops placing it.
private data class RowPlacement(
    val visit: MutableState<Any?>,
) : ModifierNodeElement<RowPlacement.Node>() {
    override fun create(): Node = Node(visit)

    override fun update(node: Node) {
        node.onUnplaced()
        node.visit = visit
    }

    class Node(
        var visit: MutableState<Any?>,
    ) : Modifier.Node(),
        LayoutAwareModifierNode,
        UnplacedAwareModifierNode {
        override fun onPlaced(coordinates: LayoutCoordinates) {
            if (visit.value == null) visit.value = Any()
        }

        override fun onUnplaced() {
            visit.value = null
        }

        override fun onDetach() = onUnplaced()
    }
}
