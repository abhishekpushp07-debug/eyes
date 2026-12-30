package studio.surfaces.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import studio.script.model.scene.PlaceRef
import studio.ui.kit.Studio

private const val WHOLE = 1f

/**
 * An open place: what he sees with [over] lying on it, under it the ways he can go, and then [below]. It draws the state
 * of the [hand] and gives it every touch. What a touch means is not decided here. [more] stands beside the levels, and a
 * [quiet] picture says nothing to a screen reader, because something else on the page says it.
 */
@Composable
@Suppress("LongParameterList") // Three places on the page that belong to others.
internal fun PlaceScreen(
    place: PlaceRef,
    media: PlaceMedia,
    hand: PlaceHand,
    quiet: Boolean = false,
    more: @Composable (PlacePage) -> Unit = {},
    over: @Composable BoxScope.() -> Unit = {},
    below: @Composable ColumnScope.() -> Unit,
) {
    // A turned phone builds the page again, but he does not come in again.
    val inside = rememberSaveable(place.id.value) { mutableStateOf(false) }
    val page = remember(place, media, hand) { PlacePage(place, media, hand, enters = !inside.value) }
    LaunchedEffect(page) { inside.value = true }
    val at = hand.state.at
    val model = rememberModel(page)
    // Until the model can be seen the drawing stands in its place, and nobody shall take one for the other.
    val waits = at.showing == Showing.MODEL && !model.shows()
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        Box(Modifier.fillMaxWidth().weight(WHOLE)) {
            val said = if (quiet) Modifier.clearAndSetSemantics {} else Modifier
            PlacePicture(page, model, waits, said.matchParentSize())
            over()
        }
        PlaceWays(page, if (waits) Showing.PLAN else at.showing, more)
        below()
    }
}
