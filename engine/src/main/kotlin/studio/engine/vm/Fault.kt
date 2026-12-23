package studio.engine.vm

import studio.engine.world.EngineFault
import studio.engine.world.Status
import studio.kernel.ProblemCode

/** Retain the immutable checkpoint from before this input and emit only a safe fault reason. */
internal fun Execution.raiseFault(
    code: ProblemCode,
    message: String,
) {
    val problem = EngineFault(code, world.cursor.pc, message)
    world = world.copy(status = Status.FAULTED, fault = problem, lastGood = start)
    emits.add(Emit.Faulted(problem))
    block = Block.Faulted
}

internal fun Execution.contentFault(): Step {
    fault(ProblemCode.ENGINE_OP_INVALID, "Invalid compiled instruction data")
    return finish()
}
