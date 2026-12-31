package studio.apps.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import studio.apps.photos.view.StoryLinks
import studio.apps.photos.view.Table
import studio.apps.photos.view.pictureDeck
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.minimumTouchTarget
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.shell.PageBackHandler
import studio.ui.phone.shell.reportPhoneHeader

private const val FILL = 1f

/** The one place that remembers the visit. Every change starts from the newest one, never from what a page last drew. */
@Stable
internal class Seat {
    var visit by mutableStateOf(Visit())
        private set

    /** Where the list of the albums stands. The rows of a page have their spots in the visit. */
    val shelf = LazyListState()

    /** The grid on the glass. It tells the visit where it stood only when it goes. */
    var grid: Tiles? = null

    /** Where he stands this moment. */
    fun now(): Visit = visit.keep(visit.place, grid?.spot())

    fun move(step: (Visit) -> Visit) {
        visit = step(visit)
    }
}

@Composable
internal fun photosScreen(
    gallery: Gallery,
    seat: Seat,
    images: PhotoSlot?,
    links: StoryLinks = StoryLinks(),
) {
    val here = gallery.admit(seat.visit)
    // What is gone is left for good. Else it would open by itself when it comes back.
    SideEffect { if (here != seat.visit) seat.move(gallery::admit) }
    val back = { seat.move { gallery.admit(it).back() ?: it } }
    if (here.back() != null) PageBackHandler(back)
    val rows = gallery.rows(here.place)
    val tiles = remember(seat, here.place) { Tiles(rows?.start(here.spot)) }
    Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        // An open picture hides the page under it from the eye. It has to hide it from the ear too.
        val under = if (here.open == null) Modifier else Modifier.clearAndSetSemantics { }
        Column(under.fillMaxSize()) {
            photosHeader(here.place, gallery, seat, back)
            when {
                rows == null -> albumList(gallery, images, seat.shelf) { to -> seat.move { it.go(to) } }
                rows.pictures.isEmpty() -> nothingIn(here.place)
                else -> placeInGrid(rows, here.place, seat, tiles, images)
            }
        }
        val open = here.open
        if (rows != null && open != null) {
            LaunchedEffect(open.picture) { tiles.bring(rows, open.picture) }
            val table =
                remember(
                    images,
                    links,
                    tiles,
                ) { Table(images, tiles::size, tiles::of, links, seat::move) }
            pictureDeck(rows, open, table)
        }
    }
}

@Composable
private fun placeInGrid(
    rows: PhotoRows,
    place: Place,
    seat: Seat,
    tiles: Tiles,
    images: PhotoSlot?,
) {
    key(seat, place) {
        DisposableEffect(tiles) {
            seat.grid = tiles
            onDispose { if (seat.grid === tiles) seat.grid = null }
        }
        photoGrid(rows, tiles, images, { spot -> seat.move { it.keep(place, spot) } }) { picture ->
            seat.move { it.look(Open(picture.key)) }
        }
    }
}

@Composable
private fun photosHeader(
    place: Place,
    gallery: Gallery,
    seat: Seat,
    back: () -> Unit,
) {
    val words = Studio.lexicon
    Row(
        Modifier
            .reportPhoneHeader()
            .fillMaxWidth()
            .minimumTouchTarget()
            .padding(horizontal = Studio.dimens.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (place != Place.Newest) {
            Pressable(back, Modifier.minimumTouchTarget(), description = words.text(P58Words.BACK)) {
                Icon(Icons.Back, null)
            }
        }
        Text(
            gallery.title(place, words),
            Modifier.weight(FILL).padding(Studio.dimens.space8).semantics { heading() },
            Studio.type.title,
        )
        if (place == Place.Newest && (gallery.albums.isNotEmpty() || gallery.bin.pictures.isNotEmpty())) {
            QuietButton(words.text(P58Words.ALBUMS), { seat.move { it.go(Place.Albums) } })
        }
    }
}

@Composable
private fun nothingIn(place: Place) {
    val words = if (place == Place.Bin) P58Words.DELETED_NONE else P58Words.EMPTY
    Box(Modifier.fillMaxSize().padding(Studio.dimens.space24), Alignment.Center) {
        Text(Studio.lexicon.text(words), color = Studio.colors.onSurfaceMedium)
    }
}
