package studio.engine.vm

import studio.engine.world.Cursor
import studio.engine.world.Item
import studio.engine.world.Status
import studio.engine.world.grant
import studio.engine.world.outcome
import studio.kernel.ProblemCode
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
        is Op.JumpUnless -> if (!op.expr.holds(world.flags)) return jump(op.to)
        is Op.Ask -> ask(op)
        is Op.Page -> page(op)
        is Op.Hold -> emits.add(Emit.Held(op.storyMinutes))
        is Op.Lock -> lock(op)
    }
    if (block == null) advance()
}

private fun Execution.grantPin(op: Op.Grant) {
    if (op.pin in world.inventory) return
    world = world.copy(inventory = world.inventory.grant(op.pin, world.nextSeq))
    item(Item.PinDrop(world.nextSeq, world.clock, op.pin))
    emits.add(Emit.PinGranted(op.pin, op.mode))
}

private fun Execution.jump(to: Int) {
    if (to <= world.cursor.pc) {
        fault(ProblemCode.ENGINE_RUNAWAY, "Looping jump target")
    } else {
        world = world.copy(cursor = Cursor(to))
    }
}

private fun Execution.ask(op: Op.Ask) {
    val index = op.interaction
    if (index !in pack.interactions.indices) return fault(ProblemCode.ENGINE_OP_INVALID, "Missing interaction")
    world = world.copy(pending = world.pending.copy(interaction = index))
    emits.add(Emit.Opened(index))
    block = Block.NeedsChoice(index)
}

private fun Execution.page(op: Op.Page) {
    if (op.page !in pack.pages.indices) return fault(ProblemCode.ENGINE_OP_INVALID, "Missing page")
    world = world.copy(pending = world.pending.copy(page = op.page))
    emits.add(Emit.PageOpened(op.page))
    block = Block.NeedsPage(op.page)
}

private fun Execution.lock(op: Op.Lock) {
    world = world.copy(clock = op.at ?: world.clock)
    emits.add(Emit.Locked(op.text, op.endsEpisode))
    if (!op.endsEpisode) return
    val result = world.finish()
    world = world.copy(status = Status.ENDED, result = result)
    emits.add(Emit.Ended(result))
    block = Block.Ended
}

internal fun Execution.accept(input: Input): String? {
    if (input !is Input.Choose) return "Expected a choice"
    if (input.interaction != world.pending.interaction) return "Interaction is not open"
    val def = pack.interactions.getOrNull(input.interaction) ?: return "Unknown interaction"
    val option = def.options.getOrNull(input.option) ?: return "Option index is out of range"
    choose(input.interaction, option)
    world = world.copy(cursor = world.cursor.outcome(pack, input.interaction, input.option))
    return null
}
