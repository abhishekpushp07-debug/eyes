package studio.surfaces.place

import studio.engine.place.Places.Ask
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.scene.PlaceRef
import java.util.WeakHashMap

/**
 * Where the player stood last in each room, and the lengths he kept there. A question and the page of the pin show the
 * same room, so he comes back to it as he left it, and only his hand is empty.
 */
internal class PlaceMemory(
    private val playback: Long,
) {
    private class Left(
        val at: Whereabouts,
        val shelf: TapeShelf,
    )

    private val rooms = mutableMapOf<AssetId, Left>()

    fun open(
        place: PlaceRef,
        ask: Ask?,
        means: PlaceMeans,
    ): OpenPlace {
        val session = PlaceSession(place)
        val left = rooms[place.id] ?: return OpenPlace(place, ask, session.open(means))
        return OpenPlace(place, ask, session.again(left.at, means), left.shelf)
    }

    fun leave(open: OpenPlace) {
        rooms[open.place.id] = Left(open.state.at, open.shelf)
    }

    companion object {
        /** By the session, because the settings take every page away while the story goes on. */
        private val memories = WeakHashMap<TitleSession, PlaceMemory>()

        /** An episode that is played again begins with rooms nobody has been in. */
        fun of(session: TitleSession): PlaceMemory {
            val now = session.state.value.playback
            val old = memories[session]?.takeIf { it.playback == now }
            return old ?: PlaceMemory(now).also { memories[session] = it }
        }
    }
}
