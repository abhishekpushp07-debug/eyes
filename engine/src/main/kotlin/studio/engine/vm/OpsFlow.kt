package studio.engine.vm

import studio.engine.world.Cursor
import studio.kernel.ProblemCode

internal fun Execution.jump(
    to: Int,
    taken: Boolean = true,
) {
    val pc = world.cursor.pc
    when {
        to == pc -> fault(ProblemCode.ENGINE_RUNAWAY, "Self jump cannot advance")
        to < pc -> fault(ProblemCode.ENGINE_BACKWARD_JUMP, "Jump target precedes instruction")
        to !in pack.ops.indices -> fault(ProblemCode.ENGINE_OP_INVALID, "Jump target is out of range")
        taken -> world = world.copy(cursor = Cursor(to))
        else -> advance()
    }
}
