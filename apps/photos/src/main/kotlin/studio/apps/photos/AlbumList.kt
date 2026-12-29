package studio.apps.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import studio.ui.kit.components.Icon
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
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
        val press = Modifier.clickable(role = Role.Button) { open(Place.Album(album.id)) }
        Row(
            (if (album.rows == null) Modifier else press)
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = said }
                .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space8),
            horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (album.rows == null) shutCover() else covers.Tile(album.cover?.held?.cover, Modifier.size(COVER.dp))
            Text(album.name, Modifier.weight(FILL))
            album.count?.let { Text(it, style = Studio.type.label, color = Studio.colors.onSurfaceMedium) }
        }
    }
}

/** A closed album shows neither a picture nor how many there are. */
@Composable
private fun shutCover() {
    Box(Modifier.size(COVER.dp).background(Studio.colors.surface1), Alignment.Center) {
        Icon(Icons.Lock, null, Modifier.size(Studio.dimens.space24), Studio.colors.onSurfaceMedium)
    }
}
