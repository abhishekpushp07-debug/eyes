package studio.surfaces.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import studio.script.model.scene.PlaceRef
import studio.ui.kit.Studio

/** So high the picture stays, and a finger can work in it. On a page with less room than that for both it has the half. */
private const val PICTURE_DP = 180
private const val HALF = 2
private const val NONE = 0

/**
 * An open place: what he sees with [over] lying on it, under it the ways he can go, then [below], and at the end [foot].
 * It draws the state of the [hand] and gives it every touch. What a touch means is not decided here. [more] stands beside
 * the levels, and a [quiet] picture says nothing to a screen reader, because something else on the page says it.
 */
@Composable
@Suppress("LongParameterList") // Four places on the page that belong to others.
internal fun PlaceScreen(
    place: PlaceRef,
    media: PlaceMedia,
    hand: PlaceHand,
    quiet: Boolean = false,
    more: @Composable (PlacePage) -> Unit = {},
    over: @Composable BoxScope.() -> Unit = {},
    foot: @Composable () -> Unit = {},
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
    Stacked(
        picture = {
            Box {
                val said = if (quiet) Modifier.clearAndSetSemantics {} else Modifier
                PlacePicture(page, model, waits, said.matchParentSize())
                over()
            }
        },
        rows = {
            Column(scrolls()) {
                PlaceWays(page, if (waits) Showing.PLAN else at.showing, more)
                below()
            }
        },
        foot = { Box { foot() } },
    )
}

/**
 * The [foot] is whole before anything else gets its height, because without it nobody gets out and nobody answers. The
 * [rows] scroll before the [picture] gets too low. It lies outside of them, so a finger that turns the room moves no page.
 */
@Composable
internal fun Stacked(
    picture: @Composable () -> Unit,
    rows: @Composable () -> Unit,
    foot: @Composable () -> Unit,
) = Layout(
    listOf(picture, rows, foot),
    Modifier.fillMaxSize().background(Studio.colors.surface0),
) { parts, limits ->
    val (view, middle, low) = parts.map { it.single() }
    val wide = limits.maxWidth
    val last = low.measure(Constraints(wide, wide, NONE, limits.maxHeight))
    val left = limits.maxHeight - last.height
    val tools = middle.measure(Constraints(wide, wide, NONE, left - minOf(PICTURE_DP.dp.roundToPx(), left / HALF)))
    val first = view.measure(Constraints.fixed(wide, left - tools.height))
    layout(wide, limits.maxHeight) {
        first.place(NONE, NONE)
        tools.place(NONE, first.height)
        last.place(NONE, first.height + tools.height)
    }
}
