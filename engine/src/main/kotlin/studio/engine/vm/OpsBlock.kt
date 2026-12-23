package studio.engine.vm

import studio.engine.world.PageResult
import studio.engine.world.Status
import studio.kernel.ProblemCode
import studio.script.model.ir.Op
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

internal fun Execution.ask(op: Op.Ask) {
    val index = op.interaction
    val def = pack.interactions.getOrNull(index) ?: return fault(ProblemCode.ENGINE_OP_INVALID, "Missing interaction")
    if (index in world.pending.attempts) return
    val anchor = if (def.present == Presentation.PROOF) world.proofAnchor(def.anchor) else null
    val pending = world.pending.update(index, world.pending.attempt(index).copy(anchor = anchor))
    if (def.resolve == Resolution.OPTIONAL) {
        world = world.copy(pending = pending.copy(optional = pending.optional.adding(index)))
    } else {
        if (pending.interaction != null || pending.page != null) {
            return fault(ProblemCode.ENGINE_INVARIANT, "Another interaction is blocking")
        }
        world = world.copy(pending = pending.copy(interaction = index))
        block = Block.NeedsChoice(index)
    }
    emits.add(Emit.Opened(index))
    checkPatience(index, def, anchor)
}

internal fun Execution.expireOptional(ending: Boolean = false) {
    for (index in world.pending.optional) {
        val until = pack.interactions.getOrNull(index)?.closesAt
        if (ending || (until != null && world.cursor.pc >= until)) close(index, CloseReason.EXPIRED)
    }
}

internal fun Execution.page(op: Op.Page) {
    if (op.page !in pack.pages.indices) return fault(ProblemCode.ENGINE_OP_INVALID, "Missing page")
    world = world.copy(pending = world.pending.copy(page = op.page))
    emits.add(Emit.PageOpened(op.page))
    block = Block.NeedsPage(op.page)
}

internal fun Execution.fill(input: Input.Fill): String? {
    if (input.page != world.pending.page) return "Page is not open"
    val page = pack.pages.getOrNull(input.page) ?: return "Unknown page"
    val blanks = page.lines.flatten().filterIsInstance<PagePart.Blank>()
    if (input.values.size != blanks.size) return "Supply one bank entry per blank"
    if (input.values.any { it !in page.bank.indices }) return "Bank index is out of range"
    val correct = blanks.indices.count { blanks[it].answer == page.bank[input.values[it]] }
    val result = PageResult(correct, blanks.size)
    world = world.copy(pages = world.pages.putting(input.page, result), pending = world.pending.copy(page = null))
    emits.add(Emit.PageCommitted(input.page, result.correct, result.total))
    advance()
    return null
}

internal fun Execution.hold(op: Op.Hold) {
    emits.add(Emit.Held(op.storyMinutes))
}

internal fun Execution.lock(op: Op.Lock) {
    world = world.copy(clock = op.at ?: world.clock)
    if (op.endsEpisode) {
        clearOffers()
        expireOptional(ending = true)
    }
    emits.add(Emit.Locked(op.text, op.endsEpisode))
    if (!op.endsEpisode) return
    val result = world.finish()
    world = world.copy(status = Status.ENDED, result = result)
    emits.add(Emit.Ended(result))
    block = Block.Ended
}
