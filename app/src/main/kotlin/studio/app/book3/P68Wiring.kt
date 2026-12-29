package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import studio.apps.evidence.detail.LocalPinPage
import studio.engine.place.Places
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.story.placeEntries
import studio.surfaces.place.PlaceCover
import studio.surfaces.place.PlacePlugin
import studio.surfaces.place.PlaceVisit
import studio.ui.phone.plugin.SurfacePlugin

/** Phase 68: places to turn. A question can be asked in a room, and the pin that lets into one shows it. */
internal object P68Wiring : PhaseWiring {
    override fun tools(at: PlayingTitle): List<SurfacePlugin> {
        if (at.pack.placeEntries().isEmpty()) return emptyList()
        val files = at.placeFiles()
        return listOf(PlacePlugin(at.owner, at.card) { files.media(it) })
    }

    @Composable
    override fun Around(
        at: PlayingTitle,
        content: @Composable () -> Unit,
    ) {
        val page =
            remember(at) {
                val rooms =
                    at.pack
                        .placeEntries()
                        .values
                        .associate { it.pin to it.place.id }
                val files = at.placeFiles()
                val draw: @Composable (PinId) -> Unit = { pin -> rooms[pin]?.let { Room(at, it, files) } }
                draw
            }
        CompositionLocalProvider(LocalPinPage provides page, content = content)
    }
}

/** Nothing for somebody who does not hold its pin: the engine decides, not the page. */
@Composable
private fun Room(
    at: PlayingTitle,
    id: AssetId,
    files: PlaceFiles?,
) {
    val state by at.owner.state.collectAsState()
    val place = remember(state, id) { Places.held(state).find { it.id == id } } ?: return
    PlaceCover(place) { PlaceVisit(at.owner, place, files.media(place)) }
}

private fun PlayingTitle.placeFiles(): PlaceFiles? = tools.media?.let { PlaceFiles(title, it.packs, tools.background) }
