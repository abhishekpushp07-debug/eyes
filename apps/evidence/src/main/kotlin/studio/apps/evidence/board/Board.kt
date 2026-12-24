package studio.apps.evidence.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import studio.apps.evidence.card.CardSize

internal const val BOARD_COLUMNS = 2
internal const val TILE_GAP = 8

internal data class BoardTab(
    val filter: PinFilter,
    val label: String,
)

@Composable
internal fun pinGrid(
    pins: ImmutableList<HeldPin>,
    modifier: Modifier,
    card: @Composable (HeldPin) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(BOARD_COLUMNS),
        modifier =
            modifier.semantics {
                collectionInfo = CollectionInfo(pins.size.inc() / BOARD_COLUMNS, BOARD_COLUMNS)
            },
        verticalArrangement = Arrangement.spacedBy(TILE_GAP.dp),
        horizontalArrangement = Arrangement.spacedBy(TILE_GAP.dp),
    ) {
        items(items = pins, key = { it.key }, contentType = { CardSize.Tile }) { PinCell(it, card) }
    }
}

// The lazy grid re-enters moved slots after insertion. A separate restart scope skips unchanged cards.
@Composable
private fun PinCell(
    pin: HeldPin,
    card: @Composable (HeldPin) -> Unit,
) {
    card(pin)
}
