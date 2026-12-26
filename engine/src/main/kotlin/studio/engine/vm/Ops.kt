package studio.engine.vm

import studio.script.model.ir.Op

// One exhaustive dispatch keeps every instruction visible when the sealed instruction set changes.
@Suppress("CyclomaticComplexMethod")
internal fun Execution.execute(op: Op) {
    when (op) {
        is Op.Enter -> enter(op.context)
        is Op.Say -> return bubble(op, consume = true)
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
