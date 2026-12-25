package studio.surfaces

import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target

/**
 * The Phase 21 run predates the comparison renderer. Omit only the comparison binding in this
 * in-memory fixture, preserving every story operation, outcome and label. The installed title and
 * the default ToolSession used by later phases keep the complete compiler output.
 */
internal fun beforeComparison(pack: EpisodePack): EpisodePack {
    val compare = pack.interactions.single { it.tool == "compare" }
    val index = pack.interactions.indexOf(compare)
    val pc = pack.ops.indexOfFirst { it is Op.Ask && it.interaction == index }
    check(pc in pack.ops.indices)
    val options =
        compare.options.mapIndexed { number, row ->
            OptionDef(
                row.label,
                row.say,
                row.result,
                row.pins,
                listOf(Target.Pick(number)),
                row.flags,
                row.meters,
                row.outcome,
            )
        }
    val unbound =
        InteractionDef(
            compare.present,
            compare.tool,
            compare.resolve,
            compare.prompt,
            compare.anchor,
            options,
            compare.closesAt,
        )
    return EpisodePack(
        pack.header,
        pack.ops,
        pack.interactions.mapIndexed { id, row -> if (id == index) unbound else row },
        pack.pages,
        pack.pins,
        pack.places,
        pack.assets,
        pack.direction - "choice.$pc",
        pack.infoPages,
    )
}
