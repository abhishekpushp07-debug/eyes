package studio.script.compiler.lower

import studio.kernel.SourceRef
import studio.script.compiler.resolve.Context
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext

public data class OpSourceMap(
    val refs: List<SourceRef>,
)

public data class LoweredEpisode(
    val pack: EpisodePack,
    val sources: OpSourceMap,
)

internal fun Context.toIr(): OpContext =
    when (this) {
        is Context.InThread -> OpContext.InThread(id)
        is Context.InApp -> OpContext.InApp(id)
        Context.InScene -> OpContext.InScene
    }
