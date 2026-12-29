package studio.script.compiler.bind

/** Resolve the pin namespace to a real conversation card before the usual delivery checks. */
internal fun AimBinding.bindPin(
    order: DeliveryOrder,
    proof: Int,
    defaultMessage: AimBinding.Card,
    standing: Map<AimBinding.Card, String>,
    selector: String,
): AimBinding.Result {
    val id = Regex("""pin\(([^()\s]+)\)""").matchEntire(selector)?.groupValues?.get(1)
        ?: return AimBinding.Invalid("BIND_AIM_MISSING")
    val matches = standing.filterValues { it == id }.keys
    if (matches.isEmpty()) return AimBinding.Invalid("BIND_AIM_MISSING")
    val local = matches.filter { it.thread == defaultMessage.thread }
    if (local.isEmpty()) return AimBinding.Invalid("BIND_AIM_OTHER_THREAD")
    val pin = local.singleOrNull() ?: return AimBinding.Invalid("BIND_AIM_AMBIGUOUS")
    return bind(order, proof, defaultMessage, standing.keys.filter { it.pc == pin.pc },
        AimBinding.Aim(pin.kind, pin.anchor))
}
