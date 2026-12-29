package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.PinId
import studio.script.compiler.bind.AimBinding as B
import studio.script.model.ir.Op

private fun pinId(selector: String): PinId? {
    if (!selector.startsWith("pin(") || !selector.endsWith(')')) return null
    return PinId.of(selector.substring(4, selector.lastIndex)).getOrNull()
}

/** Cards and standing events use instruction indices from the same lowered episode. */
internal fun BindingFile.proofAimsWithPins(
    order: DeliveryOrder,
    cards: List<B.Card>,
    ops: List<Op>,
    standing: List<B.Card> = cards,
    proofAt: (BindingBlock) -> ProofSite?,
): Outcome<Map<Int, B.Bound>> = proofAims(order, cards, { site, selector ->
    pinId(selector)?.let { resolvePin(order, site, cards, ops, standing, it) }
}, proofAt)

/** Standalone pin lookup when the standing cards form the entire inventory. */
internal fun B.bindPin(
    order: DeliveryOrder,
    proof: Int,
    defaultMessage: B.Card,
    ops: List<Op>,
    standing: List<B.Card>,
    selector: String,
): B.Result {
    val id = pinId(selector) ?: return B.Invalid("BIND_AIM_MISSING")
    return resolvePin(order, ProofSite(proof, defaultMessage), standing, ops, standing, id)
}

private fun resolvePin(
    order: DeliveryOrder,
    site: ProofSite,
    cards: List<B.Card>,
    ops: List<Op>,
    standing: List<B.Card>,
    id: PinId,
): B.Result {
    if (ops.getOrNull(site.pc) !is Op.Ask) return B.Invalid("BIND_AIM_NOT_PROOF")
    val matches = standing.filter { card ->
        card.kind == B.Kind.EVENT && (ops.getOrNull(card.pc) as? Op.Grant)?.pin == id
    }.distinct()
    if (matches.isEmpty()) return B.Invalid("BIND_AIM_MISSING")
    val local = matches.filter { it.thread == site.defaultMessage.thread }
    if (local.isEmpty()) return B.Invalid("BIND_AIM_OTHER_THREAD")
    val pin = local.singleOrNull() ?: return B.Invalid("BIND_AIM_AMBIGUOUS")
    if (pin !in cards) return B.Invalid("BIND_AIM_MISSING")
    // Bind the actual instruction, including any aliases, without looking it up again by text elsewhere.
    val involved = cards.filter { it.pc == pin.pc || it.pc == site.defaultMessage.pc }
    return B.bind(order, site.pc, site.defaultMessage, involved, B.Aim(pin.kind, pin.anchor))
}
