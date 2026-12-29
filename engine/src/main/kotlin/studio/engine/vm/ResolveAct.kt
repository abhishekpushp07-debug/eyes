package studio.engine.vm

import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.query.allowsInfo
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target

internal fun Execution.act(target: Target): String? {
    val selected = availableSelection(target) ?: return null
    for (index in world.actCandidates()) {
        val def = pack.interactions.getOrNull(index) ?: continue
        if (!def.acceptsActs()) continue
        val option = def.matchingOption(selected) ?: continue
        if (option !in world.pending.attempt(index).tried) return pick(Input.Choose(index, option))
    }
    return null
}

/** Only events currently useful to the VM need to be reported by the phone. */
internal fun World.actTargets(pack: EpisodePack): PersistentSet<Target> =
    actCandidates()
        .flatMap { index ->
            pack.actTargets(index, pending.attempt(index).tried)
        }.filter { allowsInfo(pack, it) }
        .toPersistentSet()

internal fun EpisodePack.actTargets(
    index: Int,
    tried: Set<Int> = emptySet(),
): PersistentSet<Target> {
    val def = interactions[index]
    return def.options.indices
        .filter { def.acceptsActs() && it !in tried }
        .flatMap { def.options[it].targets }
        .filterNot(Target::isDeclaration)
        .toPersistentSet()
}

private fun World.actCandidates(): List<Int> = listOfNotNull(pending.interaction) + pending.optional.sorted()

private fun InteractionDef.acceptsActs(): Boolean = present == Presentation.ACTION || resolve == Resolution.OPTIONAL
