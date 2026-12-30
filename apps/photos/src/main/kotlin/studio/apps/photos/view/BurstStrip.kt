package studio.apps.photos.view

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.apps.photos.Open
import studio.apps.photos.Picture
import studio.apps.photos.TileImages
import studio.script.model.words.P58Words
import studio.ui.kit.Studio

private const val PRINT = 56
private const val ONE = 1

/** The frames of a burst. They change places without any movement, so that a difference jumps to the eye. */
@Composable
internal fun burstStrip(
    picture: Picture,
    chosen: Int,
    table: Table,
    modifier: Modifier = Modifier,
) {
    val frames = picture.held.frames
    if (frames.size == ONE) return
    val side = with(LocalDensity.current) { PRINT.dp.roundToPx() }
    val prints = remember(table.images, side) { TileImages(table.images, side) }
    val row = key(picture.key) { rememberLazyListState(chosen) }
    LaunchedEffect(row, chosen) {
        if (row.layoutInfo.visibleItemsInfo.none { it.index == chosen }) row.scrollToItem(chosen)
    }
    val gap = Studio.dimens.space8
    LazyRow(
        modifier.fillMaxWidth(),
        row,
        PaddingValues(gap),
        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
    ) {
        itemsIndexed(frames, { _, frame -> frame.asset.value }) { index, frame ->
            val said = Studio.lexicon.text(P58Words.FRAME, "number" to "${index + ONE}", "count" to "${frames.size}")
            val edge = if (index == chosen) Studio.colors.onSurfaceHigh else Studio.colors.outline
            val look = { table.move { it.look(Open(picture.key, index)) } }
            prints.Tile(
                frame,
                Modifier
                    .size(PRINT.dp)
                    .border(if (index == chosen) Studio.dimens.space2 else Studio.dimens.outline, edge)
                    .selectable(index == chosen, role = Role.RadioButton, onClick = look)
                    .semantics { contentDescription = said },
            )
        }
    }
}
