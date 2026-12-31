package studio.apps.evidence

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.isActive
import studio.apps.evidence.board.BoardClue
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.BoardTab
import studio.apps.evidence.board.BookmarkDetail
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.LocalBoardClue
import studio.apps.evidence.board.PinFilter
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.board.boardPage
import studio.apps.evidence.board.boardTitle
import studio.apps.evidence.board.isReadOnlyBookmark
import studio.apps.evidence.board.pinGrid
import studio.apps.evidence.board.rememberBoardClue
import studio.apps.evidence.board.visibleBoards
import studio.apps.evidence.card.CardSize
import studio.apps.evidence.card.PinCard
import studio.apps.evidence.card.PinCardData
import studio.apps.evidence.card.PinThumbnail
import studio.apps.evidence.detail.DetailActions
import studio.apps.evidence.detail.EvidenceActions
import studio.apps.evidence.detail.MountedPinDetail
import studio.apps.evidence.mine.PlayerPins
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.script.model.ir.PinDef
import studio.script.model.ir.Target
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.minimumTouchTarget
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.NightBoard
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.shell.Steady

/** Resolve labels only for the revealed inventory. An unbound title can still show a held identifier. */
public fun evidenceApp(
    episode: String = "",
    grant: (PinId) -> PinDef? = { null },
): AppPlugin = evidenceApp(null, episode, grant)

public fun evidenceApp(
    actions: EvidenceActions?,
    episode: String = "",
    grant: (PinId) -> PinDef? = { null },
): AppPlugin =
    EvidencePlugin(
        episode,
        { id ->
            val definition = grant(id)?.takeIf { it.id == id }
            val origin = PinSource(id.value, episode.ifBlank { id.value }, null, episode)
            HeldPin(id.value, definition?.title ?: id.value, definition?.description.orEmpty(), origin, false)
        },
        actions,
    )

/** A host owns one playback. Its inventory and selected filter expire together. */
internal class EvidencePlugin(
    private val episode: String,
    private val grant: (PinId) -> HeldPin?,
    private val actions: EvidenceActions? = null,
    private val tile: @Composable (HeldPin) -> Unit = { EvidenceTile(it) },
) : AppPlugin {
    override val kind = "evidence"
    override val defaultIcon get() = Icons.Pin
    override val labelKey = LexKeys.EVIDENCE_TITLE

    override fun badge(state: SessionState) = NO_BADGE

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        // What he left on the board is found under these: an object has another number in every process.
        key(Steady(host), route.app, episode, Steady(grant)) {
            val words = host.lex
            val stream =
                remember(host, episode, grant, actions) {
                    val recent = actions?.media?.recent
                    val held = host.session.visibleBoards(episode, words, grant, recent)
                    actions?.bookmarks?.boards(held, words, recent) ?: held
                }
            val board by stream.collectAsState(initial = null)
            val photos = (host.services as? PhotoServices)?.images
            CompositionLocalProvider(LocalStudioLexicon provides words, LocalEvidencePhotos provides photos) {
                board?.let { EvidenceScreen(it, host, tile, actions, (route.target as? Target.Pin)?.id) }
            }
        }
    }

    private companion object {
        const val NO_BADGE = 0
    }
}

@Composable
private fun EvidenceScreen(
    board: BoardState,
    host: AppPluginHost,
    tile: @Composable (HeldPin) -> Unit,
    links: EvidenceActions?,
    returning: PinId?,
) {
    var selected by rememberBoardClue(host, board, returning)
    val saved = remember { PlayerPins(BOOKMARK_LIMIT) }
    val owner = selected
    val current = owner?.let { board[it.key] }
    if (current == null) {
        val render: @Composable (HeldPin) -> Unit =
            remember(tile, owner) {
                { pin ->
                    val open = { selected = BoardClue(pin, host.session::clueScope) }
                    BoardTile({ selected === owner }, open) { tile(pin) }
                }
            }
        val card: (HeldPin) -> Unit = { selected = BoardClue(it, host.session::clueScope) }
        return boardPage(board, links?.bookmarks?.papers, card) { BoardContent(board, night = it, tile = render) }
    }
    val scope = rememberCoroutineScope()
    val active = { scope.isActive && selected === owner }
    val close: () -> Unit = { if (active()) selected = null }
    if (current.isReadOnlyBookmark && links?.bookmarks != null) {
        return BookmarkDetail(current, links.bookmarks, active, close)
    }
    val actions = current.detailActions(host, saved, active, close)
    CompositionLocalProvider(LocalBoardClue provides owner) {
        MountedPinDetail(current, actions, links, LocalEvidencePhotos.current)
    }
}

private fun HeldPin.detailActions(
    host: AppPluginHost,
    saved: PlayerPins,
    active: () -> Boolean,
    close: () -> Unit,
): DetailActions =
    DetailActions(
        back = close,
        active = active,
        rename = { value ->
            active() && saved.rename(this, value) { host.intent(Intent.NamePin(PinId(key), it)) }
        },
        remove = {
            val drop = Input.DropPin.of(PinId(key))
            if (active() && player && drop != null) {
                saved.remove(this) { host.intent(Intent.Play(drop)) }
                close()
            }
        },
    )

/** Each keyed grid item owns its press, even after the same pin is shown again. */
@Composable
private fun BoardTile(
    current: () -> Boolean,
    open: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val guardedOpen = {
        val allowed = scope.isActive && current()
        if (allowed) open()
        allowed
    }
    val action = Modifier.semantics { onClick(action = guardedOpen) }
    Column(action.clickable(role = Role.Button) { if (!guardedOpen()) return@clickable }) { content() }
}

private const val BOOKMARK_LIMIT = 60

@Composable
internal fun BoardContent(
    board: BoardState,
    initial: PinFilter = PinFilter.All,
    night: NightBoard? = null,
    tile: @Composable (HeldPin) -> Unit = { EvidenceTile(it) },
) {
    val words = Studio.lexicon
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space16)) {
        boardTitle(night)
        Inventory(board, words, tile, initial)
    }
}

@Composable
private fun Inventory(
    board: BoardState,
    words: Lexicon,
    tile: @Composable (HeldPin) -> Unit,
    initial: PinFilter,
) {
    var selected by remember { mutableStateOf(initial) }
    val tabs = remember(board, words) { board.filters(words) }
    val filter = selected.takeIf { value -> tabs.any { it.filter == value } } ?: PinFilter.All
    Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup()) {
        for (tab in tabs) {
            val active = tab.filter == filter
            val face = if (active) Studio.colors.surface2 else Studio.colors.surface0
            Text(
                tab.label,
                Modifier
                    .background(face, Studio.shapes.pill)
                    .minimumTouchTarget()
                    .selectable(active, role = Role.Tab) { selected = tab.filter }
                    .padding(Studio.dimens.space12),
                color = if (active) Studio.colors.accent else Studio.colors.onSurfaceMedium,
                style = Studio.type.label,
            )
        }
    }
    val rows = remember(board, filter) { board.filter(filter) }
    if (rows.isEmpty()) {
        val empty = if (board.newest.isEmpty()) LexKeys.EVIDENCE_EMPTY else LexKeys.EVIDENCE_NO_MATCHES
        Text(words.text(empty))
    } else {
        pinGrid(rows, Modifier, tile)
    }
}

private fun BoardState.filters(words: Lexicon): List<BoardTab> =
    buildList {
        add(BoardTab(PinFilter.All, words.text(LexKeys.EVIDENCE_ALL)))
        add(BoardTab(PinFilter.Mine, words.text(LexKeys.EVIDENCE_MINE)))
        val groups = hashSetOf<PinFilter>()
        for (pin in newest) {
            val origin = pin.source
            val episode = PinFilter.Episode(origin.episode)
            if (origin.episode.isNotBlank() && groups.add(episode)) add(BoardTab(episode, origin.episode))
            val thread = origin.thread?.let(PinFilter::Thread) ?: continue
            if (groups.add(thread)) add(BoardTab(thread, origin.label))
        }
    }

private val LocalEvidencePhotos = staticCompositionLocalOf<PhotoSlot?> { null }

@Composable
internal fun EvidenceTile(pin: HeldPin) {
    Column {
        val meta = Studio.type.meta
        Box(Modifier.heightIn(min = with(LocalDensity.current) { meta.lineHeight.toDp() })) {
            if (!pin.player && pin.key != pin.title) {
                Text(pin.key, style = meta, color = Studio.colors.onSurfaceMedium)
            }
        }
        val slot = LocalEvidencePhotos.current
        val image = pin.source.thumbnail
        val preview = if (slot != null && image != null) PinThumbnail(image, slot) else null
        PinCard(PinCardData.from(pin), CardSize.Tile, thumbnail = preview)
    }
}
