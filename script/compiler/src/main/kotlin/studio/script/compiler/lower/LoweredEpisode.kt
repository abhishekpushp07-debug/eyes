package studio.script.compiler.lower

import studio.kernel.SourceRef
import studio.script.compiler.resolve.Context
import studio.script.compiler.sem.Present
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

/** The line of every instruction, and of every answer by question and option. */
public data class OpSourceMap(
    val refs: List<SourceRef>,
    val options: List<List<SourceRef>> = emptyList(),
)

public data class LoweredEpisode(
    val pack: EpisodePack,
    val sources: OpSourceMap,
    val tables: StoryData = StoryData(),
)

internal fun Context.toIr(): OpContext =
    when (this) {
        is Context.InThread -> OpContext.InThread(id)
        is Context.InApp -> OpContext.InApp(id)
        Context.InScene -> OpContext.InScene
    }

internal fun Present.toIr(): Presentation =
    when (this) {
        Present.Card -> Presentation.CARD
        Present.Reply -> Presentation.REPLY
        Present.Proof -> Presentation.PROOF
        is Present.Tool -> Presentation.TOOL
    }
