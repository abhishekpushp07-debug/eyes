package studio.engine.vm

import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

internal val InteractionDef.dismissible: Boolean
    get() = resolve == Resolution.OPTIONAL || (present == Presentation.PROOF && resolve == Resolution.PATIENCE)

internal fun Execution.dismiss(index: Int): String? {
    val def = open(index) ?: return "Interaction is not open"
    if (!def.dismissible) return "An answer is required"
    val pending = world.pending
    val record = pending.attempt(index)
    if (record.dismissed) return "Interaction is already set aside"
    val next =
        pending.update(index, record.copy(dismissed = true)).copy(
            interaction = pending.interaction?.takeUnless { it == index },
            optional = pending.optional.adding(index),
        )
    world = world.copy(pending = next)
    if (pending.interaction == index) advance()
    return null
}
