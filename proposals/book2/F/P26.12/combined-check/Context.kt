package studio.script.compiler.lower

import studio.script.compiler.resolve.Context
import studio.script.model.ir.OpContext

internal fun Context.toIr(): OpContext = when (this) {
    is Context.InThread -> OpContext.InThread(id)
}
