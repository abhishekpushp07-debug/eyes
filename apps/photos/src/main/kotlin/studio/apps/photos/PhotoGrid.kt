package studio.apps.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import studio.kernel.StoryDate
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoSlot

private const val SQUARE = 1f
private const val ONE = 1
private const val TOP = 0

/** A picture loader and the one size that every tile of a page asks it for. */
internal class TileImages(
    private val slot: PhotoSlot?,
    side: Int,
) {
    private val size = slot?.thumbnailSize(IntSize(side, side))

    /** The whole picture, never a cut of it: a cut would decide for the player what does not matter. */
    @Composable
    fun Tile(
        picture: Picture?,
        modifier: Modifier,
    ) {
        val asset = picture?.cover?.asset
        Box(modifier.background(Studio.colors.surface1).padding(Studio.dimens.space4), Alignment.Center) {
            if (asset == null || asset.placeholder || slot == null || size == null) {
                Icon(Icons.Image, null, Modifier.size(Studio.dimens.space24), Studio.colors.onSurfaceMedium)
            } else {
                slot.Image(remember(asset) { PhoneImage(asset) }, size, Modifier.fillMaxSize(), null)
            }
        }
    }
}

/** A sheet of contact prints. [leave] hears where the grid stood when it goes off the screen. */
@Composable
internal fun photoGrid(
    rows: PhotoRows,
    spot: Spot?,
    images: PhotoSlot?,
    leave: (Spot?) -> Unit,
    open: (Picture) -> Unit,
) {
    val state = remember { rows.start(spot).let { LazyGridState(it?.index ?: TOP, it?.offset ?: TOP) } }
    val left by rememberUpdatedState(leave)
    DisposableEffect(state) { onDispose { left(state.spot()) } }
    BoxWithConstraints {
        val columns = columns(maxWidth.value)
        val gap = Studio.dimens.space2
        val free = constraints.maxWidth - with(LocalDensity.current) { gap.roundToPx() } * (columns - ONE)
        val tiles = remember(images, free, columns) { TileImages(images, free / columns) }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            state = state,
            verticalArrangement = Arrangement.spacedBy(gap),
            horizontalArrangement = Arrangement.spacedBy(gap),
            overscrollEffect = null,
        ) {
            items(
                items = rows.rows,
                key = GridRow::key,
                span = { row -> GridItemSpan(if (row is GridRow.Day) maxLineSpan else ONE) },
                contentType = { it is GridRow.Day },
            ) { row ->
                when (row) {
                    is GridRow.Day -> dayHeading(row.date)
                    is GridRow.Tile -> photoTile(row.picture, tiles, open)
                }
            }
        }
    }
}

private fun LazyGridState.spot(): Spot? {
    val row = layoutInfo.visibleItemsInfo.firstOrNull { it.index == firstVisibleItemIndex } ?: return null
    return Spot("${row.key}", firstVisibleItemScrollOffset, row.index)
}

@Composable
private fun dayHeading(date: StoryDate?) {
    Text(
        date?.format() ?: Studio.lexicon.text(P58Words.NO_DAY),
        Modifier
            .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space12)
            .semantics { heading() },
        Studio.type.label,
        Studio.colors.onSurfaceMedium,
    )
}

@Composable
private fun photoTile(
    picture: Picture,
    images: TileImages,
    open: (Picture) -> Unit,
) {
    val words = Studio.lexicon
    val said = remember(picture, words) { picture.spoken(words) }
    Box(
        Modifier
            .aspectRatio(SQUARE)
            .clickable(role = Role.Button) { open(picture) }
            .clearAndSetSemantics { contentDescription = said },
    ) {
        images.Tile(picture, Modifier.fillMaxSize())
        val badge = picture.badge ?: return@Box
        Text(
            badge,
            Modifier
                .align(Alignment.BottomEnd)
                .padding(Studio.dimens.space4)
                .background(Studio.colors.surface0, Studio.shapes.pill)
                .padding(horizontal = Studio.dimens.space8, vertical = Studio.dimens.space2),
            Studio.type.meta,
            maxLines = ONE,
        )
    }
}
