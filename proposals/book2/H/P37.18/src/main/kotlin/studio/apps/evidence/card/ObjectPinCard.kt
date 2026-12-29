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
        /** The default is for a single pin already checked by canTurn. Use SharedHost for lists. */
        fun itemAvailable(origin: Origin): Boolean = true
        fun detail(origin: Origin, view: () -> Unit)
        /** Called only on View. Return false after releasing a failed start. */
        fun tryViewer(origin: Origin): Boolean
        fun stills(origin: Origin)
    }

    interface SharedHost : Host {
        /** Current pack's ready origins. Supply an empty set while unknown. Never start a viewer here. */
        val availableOrigins: Set<Origin>
        override fun itemAvailable(origin: Origin): Boolean = origin in availableOrigins
    }

    class Card<S : Any>(val slot: S, private val origin: Origin, private val host: Host) {
        private val offered = host.availableFor(origin)
        val showTurnGlyph: Boolean get() = offered && host.availableFor(origin)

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

private fun ObjectPinCard.Host.availableFor(origin: ObjectPinCard.Origin) = canTurn && itemAvailable(origin)

// Keep the list slot out of the detail callback and check availability again when View is tapped.
private fun ObjectPinCard.Host.openDetail(origin: ObjectPinCard.Origin, offered: Boolean) {
    detail(origin) {
        if (!offered || !availableFor(origin) || !tryViewer(origin)) stills(origin)
    }
}
