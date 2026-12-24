package studio.apps.evidence

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.BoardTab
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinFilter
import studio.apps.evidence.board.pinGrid
import studio.apps.evidence.board.visibleBoards
import studio.apps.evidence.card.CardSize
import studio.apps.evidence.card.PinCard
import studio.apps.evidence.card.PinCardData
import studio.engine.session.SessionState
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute

/** A host owns one playback. Its inventory and selected filter expire together. */
internal class EvidencePlugin(
    private val episode: String,
    private val grant: (PinId) -> HeldPin?,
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
        key(host, route.app, episode, grant) {
            val words = host.lex
            val stream =
                remember(host, episode, grant) {
                    host.session.visibleBoards(episode, words.text(LexKeys.EVIDENCE_MINE), grant)
                }
            val board by stream.collectAsState(initial = null)
            Column {
                Text(words.text(labelKey), style = Studio.type.title)
                board?.let { Inventory(it, words, tile) }
            }
        }
    }

    private companion object {
        const val NO_BADGE = 0
    }
}

@Composable
private fun Inventory(
    board: BoardState,
    words: Lexicon,
    tile: @Composable (HeldPin) -> Unit,
) {
    var selected by remember { mutableStateOf<PinFilter>(PinFilter.All) }
    val tabs = remember(board, words) { board.filters(words) }
    val filter = selected.takeIf { value -> tabs.any { it.filter == value } } ?: PinFilter.All
    Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup()) {
        for (tab in tabs) {
            Text(
                tab.label,
                Modifier
                    .heightIn(min = Studio.dimens.minTouchTarget)
                    .selectable(tab.filter == filter, role = Role.Tab) { selected = tab.filter }
                    .padding(Studio.dimens.space12),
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
            if (groups.add(episode)) add(BoardTab(episode, origin.episode))
            val thread = origin.thread?.let(PinFilter::Thread) ?: continue
            if (groups.add(thread)) add(BoardTab(thread, origin.label))
        }
    }

@Composable
internal fun EvidenceTile(pin: HeldPin) {
    Column {
        if (!pin.player) Text(pin.key, style = Studio.type.label)
        PinCard(PinCardData.from(pin), CardSize.Tile)
    }
}
