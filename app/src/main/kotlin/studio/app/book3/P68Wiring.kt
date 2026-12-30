package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import studio.apps.chat.proof.LocalPinDoor
import studio.apps.chat.proof.PinDoor
import studio.apps.evidence.detail.LocalPinPage
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.story.placeEntries
import studio.surfaces.place.PlaceCard
import studio.surfaces.place.PlacePlugin
import studio.ui.phone.plugin.SurfacePlugin

/** Phase 68: places to turn. A question can be asked in a room, and the pin that lets into one shows it. */
internal object P68Wiring : PhaseWiring {
    override fun tools(at: PlayingTitle): List<SurfacePlugin> {
        if (at.pack.placeEntries().isEmpty()) return emptyList()
        val files = at.placeFiles()
        return listOf(PlacePlugin(at.owner, at.card, at.tools.feedback.choices) { files.media(it) })
    }

    @Composable
    override fun Around(
        at: PlayingTitle,
        content: @Composable () -> Unit,
    ) {
        val rooms = remember(at) { PlaceRooms(at, at.placeFiles()) }
        // Without a key: a room that he does not hold, as after a new beginning, closes by itself.
        var visit by rememberSaveable { mutableStateOf<String?>(null) }
        val page: @Composable (PinId) -> Unit = remember(rooms) { { pin -> rooms.behind(pin)?.let { rooms.Page(it) } } }
        val door =
            remember(rooms) {
                PinDoor { pin, show, card ->
                    val room = rooms.behind(pin)
                    if (room == null) {
                        card()
                    } else {
                        PlaceCard(rooms.name(pin), { rooms.enter(room, show) { visit = room.value } }, card)
                    }
                }
            }
        CompositionLocalProvider(LocalPinPage provides page, LocalPinDoor provides door, content = content)
        visit?.let { rooms.Visit(AssetId(it)) { visit = null } }
    }
}

private fun PlayingTitle.placeFiles(): PlaceFiles? = tools.media?.let { PlaceFiles(title, it.packs, tools.background) }
