package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.vm.actTargets
import studio.engine.vm.dismissible
import studio.engine.vm.offerOptions
import studio.engine.world.Attempt
import studio.engine.world.Ctx
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.ir.Presentation as Present

public data class OptionView(
    val index: Int,
    val label: String,
    val tried: Boolean,
)

public data class AnchorView(
    val thread: ThreadId,
    val seq: Int,
)

@Suppress("LongParameterList")
public data class InteractionView(
    val index: Int,
    val present: Present,
    val tool: String?,
    val prompt: String,
    val options: PersistentList<OptionView>,
    val anchor: AnchorView?,
    val patienceLeft: Int?,
    val dismissible: Boolean,
    val hints: Int,
    val actTargets: PersistentSet<Target>,
    val context: Ctx = OpContext.InScene,
)

/** Return only facts already available to the player. Closed prompts disappear from this query. */
public fun World.interactionView(
    pack: EpisodePack,
    index: Int,
): InteractionView? {
    if (pending.interaction != index && index !in pending.optional) return null
    val def = pack.interactions.getOrNull(index) ?: return null
    val attempt = pending.attempt(index)
    val source = attempt.anchor
    val contact = source?.contact?.takeUnless { def.resolve == Resolution.COMMIT }
    return InteractionView(
        index = index,
        present = def.present,
        tool = def.tool,
        prompt = def.prompt,
        options = pack.visibleOptions(index, attempt),
        anchor = source?.seq?.let { AnchorView(source.thread, it) },
        patienceLeft = contact?.let { patience[it] },
        dismissible = def.dismissible && !attempt.dismissed,
        hints = attempt.hints,
        actTargets = pack.actTargets(index, attempt.tried).filter { allowsInfo(pack, it) }.toPersistentSet(),
        context = attempt.context,
    )
}

private fun EpisodePack.visibleOptions(
    index: Int,
    attempt: Attempt,
): PersistentList<OptionView> {
    val def = interactions[index]
    if (def.present == Present.PROOF) return persistentListOf()
    if (def.fullyBound() && !offerOptions(index, attempt.misses)) return persistentListOf()
    return def.options
        .mapIndexed { position, option ->
            OptionView(position, option.label, position in attempt.tried)
        }.toPersistentList()
}

/** An unbound option needs a list fallback even when other options have working targets. */
private fun InteractionDef.fullyBound(): Boolean =
    (present == Present.TOOL || present == Present.ACTION) &&
        options.all { option ->
            option.targets.any { it !is Target.Pick }
        }
