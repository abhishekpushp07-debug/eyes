package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.vm.ToolKinds
import studio.engine.vm.offerOptions
import studio.engine.world.Attempt
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts

/** An answer for empty hands: the writer asks for no paper behind it. */
internal fun OptionDef.needsNoPaper(): Boolean = targets.all { it is Target.Pick }

/**
 * The list of a table in a room. It names no proof that is not in his hands, for whoever picks its label would have shown
 * it. Before his misses have opened it, only the answers for empty hands stand in it.
 */
internal fun World.offeredRows(
    pack: EpisodePack,
    index: Int,
    attempt: Attempt,
): PersistentList<OptionView> {
    val question = pack.interactions[index]
    val rows = pack.visibleOptions(index, attempt)
    if (question.tool !in ToolKinds.tables) return rows
    val open = pack.offerOptions(index, attempt.misses)
    return rows
        .filter { row ->
            val option = question.options[row.index]
            option.needsNoPaper() || (open && option.targets.any(::mayBeHeld))
        }.toPersistentList()
}

/** Whether he holds a file or a message is for the session to say. */
private fun World.mayBeHeld(paper: Target): Boolean =
    when (paper) {
        is Target.Pin -> paper.id in inventory
        is SetOf -> paper.items.count(::mayBeHeld) >= paper.enough
        else -> paper.parts().all(::mayBeHeld)
    }

private fun EpisodePack.visibleOptions(
    index: Int,
    attempt: Attempt,
): PersistentList<OptionView> {
    val def = interactions[index]
    if (def.present == Presentation.PROOF) return persistentListOf()
    if (def.fullyBound() && (!offerOptions(index, attempt.misses) || def.messageSearch())) return persistentListOf()
    return def.options
        .mapIndexed { position, option ->
            OptionView(position, option.label, position in attempt.tried)
        }.toPersistentList()
}

/** Only message search needs a revealed row lookup before exposing a fallback label. */
private fun InteractionDef.messageSearch(): Boolean =
    tool == "search" && options.any { option -> option.targets.any { it is Target.Message } }

/** An unbound option needs a list fallback even when other options have working targets. */
private fun InteractionDef.fullyBound(): Boolean =
    (present == Presentation.TOOL || present == Presentation.ACTION) &&
        options.all { option ->
            option.targets.any { it !is Target.Pick }
        }
