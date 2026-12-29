package studio.engine.session

import studio.engine.world.Item
import studio.kernel.PinId

class SessionState(
    val arrival: (PinId) -> Item.PinDrop?,
    val allowed: Boolean = true,
    val playback: Long = 1L,
    val restoredThrough: Int = 0,
) {
    class PinArrival(val row: Item.PinDrop)
    fun pinArrival(id: PinId) = arrival(id)?.let(::PinArrival)
}

class TitleSession(val state: State) {
    class State(var value: SessionState)
}
