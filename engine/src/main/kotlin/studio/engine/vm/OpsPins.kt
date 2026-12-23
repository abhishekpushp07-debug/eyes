package studio.engine.vm

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.world.Item
import studio.engine.world.PinOffer
import studio.engine.world.grant
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op

internal fun Execution.grantPin(op: Op.Grant) {
    val pin = op.pin
    if (pin in world.inventory || pin in world.pending.offers) return
    if (pack.pins.none { it.id == pin }) return fault(ProblemCode.ENGINE_OP_INVALID, "Unknown grant pin")
    val fields = pack.direction["pin." + world.cursor.pc]
    val source = (fields?.get("source") as? JsonPrimitive)?.content
    if (op.mode == GrantMode.AUTO) return receive(pin, source, op.mode)
    val until = (fields?.get("until") as? JsonPrimitive)?.intOrNull
    val offers = world.pending.offers.putting(pin, PinOffer(source, until))
    world = world.copy(pending = world.pending.copy(offers = offers))
    emits.add(Emit.PinOffered(pin))
}

internal fun Execution.acceptPin(pin: PinId): String? {
    val pending = world.pending
    val offer = pending.offers[pin] ?: return "No open offer for pin $pin"
    if (offer.until != null && world.cursor.pc >= offer.until) return "The pin offer has expired"
    world = world.copy(pending = pending.copy(offers = pending.offers.removing(pin)))
    receive(pin, offer.source, GrantMode.MANUAL)
    return null
}

private fun Execution.receive(
    pin: PinId,
    source: String?,
    how: GrantMode,
) {
    val inventory = world.inventory.grant(pin, world.nextSeq, source)
    world = world.copy(inventory = inventory, stats = world.stats.copy(pinsHeld = inventory.pins.size))
    item(Item.PinDrop(world.nextSeq, world.clock, pin))
    emits.add(Emit.PinGranted(pin, how))
}

internal fun Execution.expireOffers() {
    val pending = world.pending
    if (pending.offers.isEmpty()) return
    var offers = pending.offers
    for ((pin, offer) in pending.offers) {
        if (offer.until != null && world.cursor.pc >= offer.until) offers = offers.removing(pin)
    }
    if (offers !== pending.offers) world = world.copy(pending = pending.copy(offers = offers))
}

internal fun Execution.clearOffers() {
    val pending = world.pending
    if (pending.offers.isNotEmpty()) {
        world =
            world.copy(pending = pending.copy(offers = kotlinx.collections.immutable.persistentMapOf()))
    }
}
