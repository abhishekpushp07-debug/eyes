package studio.apps.evidence.mine

import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource

/** Renames live only in the screen's saved state. Counts are supplied by the current selector. */
internal class PlayerPins(
    private val limit: Int,
    restored: Map<String, String> = emptyMap(),
) {
    private val names = restored.filterValues { valid(it) }.toMutableMap()

    fun snapshot(): Map<String, String> = names.toMap()

    private fun valid(text: String): Boolean =
        text.isNotBlank() && text.none { it.isISOControl() } &&
            text.codePointCount(text.indices.first, text.length) <= MAX_LABEL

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
    ): Boolean {
        val text = label.trim()
        if (!pin.player || !valid(text)) return false
        names[pin.key] = text
        return true
    }

    fun display(pin: HeldPin): HeldPin {
        if (!pin.player) return pin
        val name = names[pin.key] ?: return pin
        return pin.copy(title = name)
    }

    fun remove(
        pin: HeldPin,
        send: (String) -> Unit,
    ) {
        if (pin.player) {
            names.remove(pin.key)
            send(pin.key)
        }
    }

    private companion object {
        const val MAX_LABEL = 48
    }
}
