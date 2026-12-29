package studio.apps.photos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import studio.ui.kit.Studio
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.PhotoSlot

private const val COVER = 72
private const val FILL = 1f

/** One line for each album, in the order of the title. Its number is what the player finds inside. */
@Composable
internal fun albumList(
    albums: ImmutableList<AlbumShelf>,
    images: PhotoSlot?,
    open: (Place) -> Unit,
) {
    val side = with(LocalDensity.current) { COVER.dp.roundToPx() }
    val covers = remember(images, side) { TileImages(images, side) }
    StudioLazyColumn(albums.size, { albums[it].id }, { "album" }, Modifier.fillMaxSize()) { index ->
        val album = albums[index]
        val said = album.spoken(Studio.lexicon)
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { open(Place.Album(album.id)) }
                .clearAndSetSemantics { contentDescription = said }
                .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space8),
            horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            covers.Tile(album.cover, Modifier.size(COVER.dp))
            Text(album.name, Modifier.weight(FILL))
            Text("${album.count}", style = Studio.type.label, color = Studio.colors.onSurfaceMedium)
        }
    }
}
