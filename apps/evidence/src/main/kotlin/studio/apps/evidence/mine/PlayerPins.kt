package studio.apps.evidence.mine

import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import studio.engine.session.pinName

/** What he calls a pin lies in the save of the title. Counts are supplied by the current selector. */
internal class PlayerPins(
    private val limit: Int,
) {
    fun save(
        source: PinSource,
        playerCount: Int,
        send: (PinSource) -> Unit,
        atLimit: () -> Unit,
    ) {
        if (playerCount >= limit) atLimit() else send(source)
    }

    fun rename(
        pin: HeldPin,
        label: String,
        send: (String) -> Unit,
    ): Boolean {
        val name = pinName(label).takeIf { pin.player } ?: return false
        send(name)
        return true
    }

    fun remove(
        pin: HeldPin,
        send: (String) -> Unit,
    ) {
        if (pin.player) send(pin.key)
    }
}
