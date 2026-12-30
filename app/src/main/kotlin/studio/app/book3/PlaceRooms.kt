package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import studio.engine.place.Places
import studio.engine.session.SessionState
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.scene.PlaceRef
import studio.script.model.story.placeEntries
import studio.surfaces.place.PlaceCover
import studio.surfaces.place.PlaceVisit
import studio.surfaces.place.PlaceWindow
import studio.ui.phone.plugin.SurfaceRequest

/** The rooms of an episode behind their pins. The engine decides who holds one, not the pages. */
@Stable
internal class PlaceRooms(
    private val at: PlayingTitle,
    private val files: PlaceFiles?,
) {
    private val rooms =
        at.pack
            .placeEntries()
            .values
            .associate { it.pin to it.place.id }

    fun behind(pin: PinId): AssetId? = rooms[pin]

    /** What the card of the pin says. */
    fun name(pin: PinId): String =
        at.pack.pins
            .find { it.id == pin }
            ?.title ?: pin.value

    /** What stands on the page of the pin. */
    @Composable
    fun Page(room: AssetId) {
        val place = held(room) ?: return
        PlaceCover(place) { PlaceVisit(at.owner, place, files.media(place)) }
    }

    /** From the chat. When something is asked in this room, he comes back to the question: only there his hand counts. */
    fun enter(
        room: AssetId,
        show: (SurfaceRequest) -> Unit,
        visit: () -> Unit,
    ) {
        val state = at.owner.state.value
        val prompt = state.interaction?.takeIf { state.asksIn(state.holds(room)) }
        val tool = prompt?.tool
        if (tool == null) visit() else show(SurfaceRequest(tool, prompt))
    }

    /** The room over the whole phone. It closes when a question about it comes, because that brings the same room. */
    @Composable
    fun Visit(
        room: AssetId,
        close: () -> Unit,
    ) {
        val state by at.owner.state.collectAsState()
        val place = held(room)
        if (place == null || state.asksIn(place)) {
            LaunchedEffect(room) { close() }
            return
        }
        PlaceWindow(place.label, close) { PlaceVisit(at.owner, place, files.media(place)) }
    }

    @Composable
    private fun held(room: AssetId): PlaceRef? {
        val state by at.owner.state.collectAsState()
        return remember(state, room) { state.holds(room) }
    }
}

private fun SessionState.holds(room: AssetId): PlaceRef? = Places.held(this).find { it.id == room }

private fun SessionState.asksIn(place: PlaceRef?): Boolean = place != null && Places.question(this, place) != null
