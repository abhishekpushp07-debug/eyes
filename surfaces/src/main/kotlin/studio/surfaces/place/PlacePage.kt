package studio.surfaces.place

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceMoves
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.SceneViewer
import studio.render.scene3d.api.ViewerState
import studio.script.model.scene.PlaceRef

private const val FIRST_FRAME_MS = 4_000L

/** Every way through an open place, whether by a button, a pinch or a failure. All of them end in the hand. */
@Stable
internal class PlacePage(
    val place: PlaceRef,
    val media: PlaceMedia,
    val hand: PlaceHand,
    /** He has just come in: the walls of the model rise out of its drawing. */
    val enters: Boolean,
) {
    private val session = PlaceSession(place)
    val scene: PlaceScene = place.scene()

    /** What he is looking through now. */
    var moves: PlaceMoves? = null

    /** Where he looked in the room when the model failed. */
    var look: PlaceLook? = null
        private set

    /** No picture of this stand can be read. Then the drawing stands there, until there is one again. */
    var blind: Boolean by mutableStateOf(false)

    /** The stand on which he is already lets him look straight ahead again. */
    fun go(stand: String): Unit = change(session.go(hand.state, stand))

    fun show(showing: Showing): Unit = change(session.show(hand.state, showing))

    /** From a room there is no level to see, so this leads out of it. */
    fun level(id: String) {
        val state = hand.state
        val house = if (state.at.showing == Showing.ROOM) session.show(state, Showing.MODEL) else state
        change(session.level(house, id))
    }

    /** A pinch has taken him in or out. */
    fun stepped(view: PlaceView) {
        val at = hand.state.at
        when (view) {
            is PlaceView.Inside -> if (view != at.view()) hand.change(session.go(hand.state, view.stand))
            PlaceView.Outside -> if (at.showing == Showing.ROOM) show(Showing.MODEL)
            is PlaceView.Above -> Unit
        }
    }

    fun fall(from: PlaceLook? = null) {
        look = from.takeIf { hand.state.at.showing == Showing.ROOM }
        hand.change(session.fall(hand.state, media.means(place)))
    }

    private fun change(next: PlaceState) {
        if (next.at == hand.state.at) moves?.reset()
        if (next != hand.state) hand.change(next)
    }

    fun round(
        stand: String,
        image: ImageBitmap,
    ): RoundMath = RoundMath(scene.stands.first { it.id == stand }, image.width, image.height)
}

internal fun Whereabouts.view(): PlaceView =
    when (showing) {
        Showing.ROOM -> PlaceView.Inside(stand)
        Showing.MODEL -> PlaceView.Outside
        Showing.PLAN -> PlaceView.Above(level)
    }

/** The camera goes where the state is, and a step by hand becomes the state. While [held] it stays where it began. */
@Composable
internal fun Follow(
    page: PlacePage,
    moves: PlaceMoves,
    held: Boolean = false,
) {
    val at = page.hand.state.at
    // Before the next frame is drawn, so that a picture is never seen from where he was before.
    DisposableEffect(moves, at, held) {
        if (!held && moves.view.value != at.view()) moves.go(at.view())
        onDispose {}
    }
    LaunchedEffect(page, moves) { moves.view.collect(page::stepped) }
}

/** Returns when it has failed, or when somebody has waited four seconds and seen nothing. */
internal suspend fun SceneViewer.failing() {
    val first = withTimeoutOrNull(FIRST_FRAME_MS) { state.first { it !is ViewerState.Loading } }
    if (first == ViewerState.Showing) state.first { it is ViewerState.Failed }
}
