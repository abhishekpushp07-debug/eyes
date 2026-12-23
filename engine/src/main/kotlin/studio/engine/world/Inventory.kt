package studio.engine.world

import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.ChoiceResult

internal fun Inventory.grant(
    pin: PinId,
    seq: Int,
    source: String? = null,
): Inventory {
    if (pin in pins) return this
    return Inventory(pins.putting(pin, PinState(seq, source)), playerPins)
}

internal fun Inventory.use(
    pin: PinId,
    interaction: Int,
    result: ChoiceResult,
): Inventory {
    val state = pins[pin] ?: return this
    val history = state.usedIn.adding(PinUse(interaction, result))
    return Inventory(pins.putting(pin, PinState(state.grantedSeq, state.source, history)), playerPins)
}

/** Only player bookmarks have a removal operation. A request for a story id is a no-op. */
@Suppress("UNUSED_PARAMETER")
internal fun Inventory.remove(pin: PinId): Inventory = this

internal fun Inventory.save(
    thread: ThreadId,
    seq: Int,
): Inventory {
    val pin = PlayerPin(thread, seq)
    if (pin in playerPins || playerPins.size >= PLAYER_PIN_LIMIT) return this
    return Inventory(pins, playerPins.adding(pin))
}

internal fun Inventory.drop(
    thread: ThreadId,
    seq: Int,
): Inventory {
    val pin = PlayerPin(thread, seq)
    return if (pin !in playerPins) this else Inventory(pins, playerPins.removing(pin))
}

internal const val PLAYER_PIN_LIMIT = 60
