package studio.engine.vm

import studio.engine.query.allowsInfo
import studio.script.model.ir.Target

/**
 * What only the moment itself can say: whether the words stand there, whether the thing is known yet, whether an offer
 * or a limit runs. Playing a journal back never asks, because an update may have changed all of it since.
 */
internal fun Execution.refusal(input: Input): String? =
    if (input.saysItsResult()) "Only a journal says what came of it" else untimely(input)

private fun Input.saysItsResult(): Boolean =
    when (this) {
        is Input.Submit -> option != null
        is Input.Present -> option != null || left != null
        is Input.Timeout -> option != null
        is Input.Fill -> signed != null
        else -> false
    }

private fun Execution.untimely(input: Input): String? =
    when (input) {
        is Input.SavePin -> world.fault(input)
        is Input.PinIt -> "The pin offer is gone".takeIf { !offers(input) }
        is Input.Submit -> "Target index is out of range".takeIf { namesUnknown(input) }
        is Input.Dismiss -> "An answer is required".takeIf { open(input.interaction)?.dismissible == false }
        is Input.Timeout -> open(input.interaction)?.let { pack.silenceFault(input.interaction) }
        else -> null
    }

/** What he holds already he may touch again: it gives him nothing and is no fault. */
private fun Execution.offers(input: Input.PinIt): Boolean {
    if (input.pin in world.inventory) return true
    val offer = world.pending.offers[input.pin] ?: return false
    return offer.until == null || world.cursor.pc < offer.until
}

private fun Execution.namesUnknown(input: Input.Submit): Boolean {
    val number = input.target as? Target.Pick ?: return false
    val thing = open(input.interaction)?.declared(number) ?: return false
    return !world.allowsInfo(pack, thing)
}
