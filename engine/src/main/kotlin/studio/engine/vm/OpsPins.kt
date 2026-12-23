package studio.engine.vm

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.world.Item
import studio.engine.world.PinOffer
import studio.engine.world.grant
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

internal fun Execution.grantPin(
    op: Op.Grant,
    pc: Int = world.cursor.pc,
) {
    val pin = op.pin
    if (pin in world.inventory || pin in world.pending.offers) return
    if (pack.pins.none { it.id == pin }) return fault(ProblemCode.ENGINE_OP_INVALID, "Unknown grant pin")
    val fields = pack.direction["pin.$pc"]
    val source = (fields?.get("source") as? JsonPrimitive)?.content
    if (op.mode == GrantMode.AUTO) return receive(pin, source, op.mode)
    val action = precedingAction(pc)
    if (action != null && !won(action)) return
    val until = (fields?.get("until") as? JsonPrimitive)?.intOrNull ?: action?.let { pack.interactions[it].closesAt }
    val offers = world.pending.offers.putting(pin, PinOffer(source, until))
    world = world.copy(pending = world.pending.copy(offers = offers))
    emits.add(Emit.PinOffered(pin))
}

/** A manual grant immediately after an optional action is conditional on actually taking it. */
private fun Execution.precedingAction(pc: Int): Int? {
    val ask = pack.ops.getOrNull(pc.dec()) as? Op.Ask ?: return null
    val def = pack.interactions.getOrNull(ask.interaction) ?: return null
    return ask.interaction.takeIf { def.present == Presentation.ACTION && def.resolve == Resolution.OPTIONAL }
}

private fun Execution.won(index: Int): Boolean {
    val settled = world.pending.attempt(index).settled ?: return false
    return pack.interactions[index].options[settled].result == ChoiceResult.RIGHT
}

internal fun Execution.offerActionPin(index: Int) {
    val pc = pack.ops.indexOfFirst { it is Op.Ask && it.interaction == index }.inc()
    val grant = pack.ops.getOrNull(pc) as? Op.Grant ?: return
    if (grant.mode == GrantMode.MANUAL && precedingAction(pc) == index) grantPin(grant, pc)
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
