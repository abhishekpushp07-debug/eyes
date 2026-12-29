package studio.apps.evidence.card

/** One image-slot request for a row, board tile, picker, notification or detail header. */
internal class ObjectPinCard<S : Any>(
    private val imageSlot: (String) -> S?,
    private val host: Host,
) {
    data class State(val id: String?, val stills: List<String>)
    data class Origin(val pin: String, val state: String?, val still: String)

    interface Host {
        /** Cheap capability and settings check. Unknown, disabled and unavailable all return false. */
        val canTurn: Boolean
        fun detail(origin: Origin, view: () -> Unit)
        /** Called only on View. Return false after releasing a failed start. */
        fun tryViewer(origin: Origin): Boolean
        fun stills(origin: Origin)
    }

    class Card<S : Any>(val slot: S, private val origin: Origin, private val host: Host) {
        private val offered = host.canTurn
        val showTurnGlyph: Boolean get() = offered && host.canTurn

        fun open() = host.openDetail(origin, showTurnGlyph)
    }

    /** Retain just the opening IDs. Never substitute a later angle or a different state. */
    fun bind(pin: String, states: List<State>): Card<S>? {
        val state = states.firstOrNull() ?: return null
        val still = state.stills.firstOrNull() ?: return null
        if (pin.isBlank() || state.id?.isBlank() == true || still.isBlank()) return null
        return Card(imageSlot(still) ?: return null, Origin(pin, state.id, still), host)
    }
}

// Keep the list slot out of the detail callback and check availability again when View is tapped.
private fun ObjectPinCard.Host.openDetail(origin: ObjectPinCard.Origin, offered: Boolean) {
    detail(origin) {
        if (!offered || !canTurn || !tryViewer(origin)) stills(origin)
    }
}
