package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.script.compiler.bind.AimBinding as B

private val pinSelector = Regex("""pin\(([^()\s,"']+)\)""")

private fun pinId(selector: String) = pinSelector.matchEntire(selector)?.groupValues?.get(1)
    ?.takeUnless { id -> id.any { it.isWhitespace() || it.isISOControl() } }

/** Supply the complete card inventory and the subset that displays a pin. */
internal fun BindingFile.proofAimsWithPins(
    order: DeliveryOrder,
    cards: List<B.Card>,
    standing: Map<B.Card, String>,
    proofAt: (BindingBlock) -> ProofSite?,
): Outcome<Map<Int, B.Bound>> = proofAims(order, cards, { site, selector ->
    pinId(selector)?.let { resolvePin(order, site, cards, standing, it) }
}, proofAt)

/** Standalone pin lookup when the standing cards form the entire inventory. */
internal fun B.bindPin(
    order: DeliveryOrder,
    proof: Int,
    defaultMessage: B.Card,
    standing: Map<B.Card, String>,
    selector: String,
): B.Result {
    val id = pinId(selector) ?: return B.Invalid("BIND_AIM_MISSING")
    return resolvePin(order, ProofSite(proof, defaultMessage), standing.keys.toList(), standing, id)
}

private fun resolvePin(
    order: DeliveryOrder,
    site: ProofSite,
    cards: List<B.Card>,
    standing: Map<B.Card, String>,
    id: String,
): B.Result {
    val matches = standing.filterValues { it == id }.keys
    if (matches.isEmpty()) return B.Invalid("BIND_AIM_MISSING")
    val local = matches.filter { it.thread == site.defaultMessage.thread }
    if (local.isEmpty()) return B.Invalid("BIND_AIM_OTHER_THREAD")
    val pin = local.singleOrNull() ?: return B.Invalid("BIND_AIM_AMBIGUOUS")
    if (pin !in cards) return B.Invalid("BIND_AIM_MISSING")
    // Bind the actual instruction, including any aliases, without looking it up again by text elsewhere.
    val involved = cards.filter { it.pc == pin.pc || it.pc == site.defaultMessage.pc }
    return B.bind(order, site.pc, site.defaultMessage, involved, B.Aim(pin.kind, pin.anchor))
}
