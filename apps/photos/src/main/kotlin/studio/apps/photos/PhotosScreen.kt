package studio.apps.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
internal class Seat(
    val playback: Long,
) {
    var visit by mutableStateOf(Visit())
        private set

    fun move(step: (Visit) -> Visit) {
        visit = step(visit)
    }
}

@Composable
internal fun photosScreen(
    gallery: Gallery,
    seat: Seat,
    images: PhotoSlot?,
) {
    val here = gallery.admit(seat.visit)
    val back = { seat.move { gallery.admit(it).back() ?: it } }
    if (here.back() != null) PageBackHandler(back)
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        photosHeader(here.place, gallery, seat, back)
        val rows = gallery.rows(here.place)
        when {
            rows == null -> {
                albumList(gallery.albums, images) { to -> seat.move { it.go(to) } }
            }

            rows.pictures.isEmpty() -> {
                nothingYet()
            }

            else -> {
                key(here.place) {
                    val place = here.place
                    photoGrid(rows, here.spot, images, { spot -> seat.move { it.keep(place, spot) } }) { picture ->
                        seat.move { it.look(picture.key) }
                    }
                }
            }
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
        if (place == Place.Newest && gallery.albums.isNotEmpty()) {
            QuietButton(words.text(P58Words.ALBUMS), { seat.move { it.go(Place.Albums) } })
        }
    }
}

@Composable
private fun nothingYet() {
    Box(Modifier.fillMaxSize().padding(Studio.dimens.space24), Alignment.Center) {
        Text(Studio.lexicon.text(P58Words.EMPTY), color = Studio.colors.onSurfaceMedium)
    }
}
