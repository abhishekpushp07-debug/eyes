package studio.engine.vm

import studio.engine.world.current
import studio.engine.world.outcome
import studio.script.model.ir.Op

// One exhaustive dispatch keeps every instruction visible when the sealed instruction set changes.
@Suppress("CyclomaticComplexMethod")
internal fun Execution.execute(op: Op) {
    when (op) {
        is Op.Enter -> enter(op.context)
        is Op.Say -> bubble(op)
        is Op.Sys -> system(op)
        is Op.Narrate -> narrate(op)
        is Op.Scene -> scene(op)
        is Op.Grant -> grantPin(op)
        is Op.Jump -> return jump(op.to)
        is Op.JumpUnless -> return jump(op.to, !op.expr.holds(world.flags))
        is Op.Ask -> ask(op)
        is Op.Page -> page(op)
        is Op.Hold -> hold(op)
        is Op.Lock -> lock(op)
    }
    if (block == null) advance()
}

internal fun Execution.accept(input: Input): String? {
    if (input is Input.Send) {
        val op = world.cursor.current(pack)
        if (op !is Op.Say || op.from != world.player || world.cursor.frame != null) return "No pending send"
        visited.add(world.cursor.pc)
        bubble(op)
        advance()
        return null
    }
    if (input is Input.PinIt) return acceptPin(input.pin)
    if (input is Input.Fill) return fill(input)
    if (input !is Input.Choose) return "Expected a choice"
    return acceptChoice(input)
}

private fun Execution.acceptChoice(input: Input.Choose): String? {
    if (input.interaction != world.pending.interaction &&
        input.interaction !in world.pending.optional
    ) {
        return "Interaction is not open"
    }
    val def = pack.interactions.getOrNull(input.interaction) ?: return "Unknown interaction"
    val option = def.options.getOrNull(input.option) ?: return "Option index is out of range"
    choose(input.interaction, option)
    world = world.copy(cursor = world.cursor.outcome(pack, input.interaction, input.option))
    return null
}
