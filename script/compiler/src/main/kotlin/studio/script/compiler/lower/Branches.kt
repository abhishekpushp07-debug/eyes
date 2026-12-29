package studio.script.compiler.lower

import studio.kernel.FlagExpr
import studio.script.model.ir.Op

/** Branch blocks are flat and their closing marker names the next main-timeline offset. */
internal class Branches {
    private var open: Int? = null
    private val targets = mutableMapOf<Int, Int>()

    val active: Boolean get() = open != null

    fun open(index: Int) {
        check(open == null)
        open = index
    }

    fun close(after: Int) {
        targets[checkNotNull(open)] = after
        open = null
    }

    fun resolve(ops: List<Op>): List<Op> {
        check(open == null)
        return ops.mapIndexed { index, op ->
            if (op is Op.JumpUnless) op.copy(to = targets.getValue(index)) else op
        }
    }
}

/** For each op the condition of the branch it stands in. Blocks are flat, so one look ahead is enough. */
internal fun List<Op>.conditions(): List<FlagExpr?> {
    var block: Op.JumpUnless? = null
    return mapIndexed { pc, op ->
        val open = block?.takeIf { pc < it.to }
        block = op as? Op.JumpUnless ?: open
        open?.expr
    }
}
