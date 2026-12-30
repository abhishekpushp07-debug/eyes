package studio.engine.vm

import studio.engine.world.Answered
import studio.engine.world.outcome
import studio.script.model.ir.Target

/** Optional answers may arrive at a different stop. Only the matching ask consumes the current op. */
internal fun Execution.answer(
    index: Int,
    option: Int,
    retry: Boolean,
    given: Target? = null,
    late: Boolean = false,
) {
    val selected = pack.interactions[index].options[option]
    val record = world.pending.attempt(index)
    val answers = record.answers.adding(Answered(option, given, world.nextSeq, world.clock, late))
    world = world.copy(pending = world.pending.update(index, record.copy(answers = answers)))
    effects(selected)
    if (!retry) close(index, CloseReason.CHOSEN, option)
    playOutcome(index, option, retry)
}

internal fun Execution.playOutcome(
    index: Int,
    option: Int,
    retry: Boolean,
) {
    val destination = world.pending.attempt(index).context
    if (destination != world.context) {
        resumeContext = world.context
        world = world.copy(context = destination)
    }
    val def = pack.interactions[index]
    if (def.tool !in ToolKinds.quiet) playerLine(def.options[option], Input.Choose(index, option))
    val cursor = world.cursor.outcome(pack, index, option)
    world = world.copy(cursor = if (retry) cursor.copy(pc = world.cursor.pc) else cursor)
}
