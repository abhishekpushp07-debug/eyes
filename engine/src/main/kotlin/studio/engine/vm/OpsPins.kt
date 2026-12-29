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
    if (pin in world.inventory || (op.mode == GrantMode.MANUAL && pin in world.pending.offers)) return
    if (pack.pins.none { it.id == pin }) return fault(ProblemCode.ENGINE_OP_INVALID, "Unknown grant pin")
    val fields = pack.direction["pin.$pc"]
    val source = (fields?.get("source") as? JsonPrimitive)?.content
    if (op.mode == GrantMode.AUTO) return receive(pin, source, op.mode)
    val action = precedingAction(pc)
    if (action != null && !won(action)) return
    val until = (fields?.get("until") as? JsonPrimitive)?.intOrNull ?: action?.let { pack.interactions[it].closesAt }
    val offers = world.pending.offers.putting(pin, PinOffer(source, until, world.context))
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

/** Live he can only take what lies there. A journal may take what the story has handed him since, and that is no fault. */
internal fun Execution.acceptPin(pin: PinId): String? {
    if (pin in world.inventory) return null
    val offer = world.pending.offers[pin] ?: return "No open offer for pin $pin"
    if (offer.until != null && world.cursor.pc >= offer.until) return "The pin offer has expired"
    val waiting = world.context
    world = world.copy(context = offer.context)
    receive(pin, offer.source, GrantMode.MANUAL)
    if (world.context != waiting) world = world.copy(context = waiting)
    return null
}

/** What he holds lies nowhere any more, whoever put it into his hand. */
private fun Execution.receive(
    pin: PinId,
    source: String?,
    how: GrantMode,
) {
    val inventory = world.inventory.grant(pin, world.nextSeq, source)
    val pending = world.pending.copy(offers = world.pending.offers.removing(pin))
    world =
        world.copy(inventory = inventory, pending = pending, stats = world.stats.copy(pinsHeld = inventory.pins.size))
    item(Item.PinDrop(world.nextSeq, world.clock, pin))
    emits.add(Emit.PinGranted(pin, how))
}
