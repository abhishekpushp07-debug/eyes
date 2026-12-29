package studio.engine.vm

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.query.allowsInfo
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.Fold
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.ir.withParts

internal fun Execution.submit(input: Input.Submit): String? {
    val index = input.interaction
    val def = open(index) ?: return "Interaction is not open"
    if (def.present != Presentation.TOOL && def.present != Presentation.ACTION) return "No target is requested"
    val target = input.target
    if (input.saved && !holdsMessage(input)) return "Message is not saved"
    if (target is Target.Pick) {
        val option =
            def.numberedOption(target.index) { world.allowsInfo(pack, it) } ?: return "Target index is out of range"
        return pick(Input.Choose(index, option), target.takeIf { def.names(option) })
    }
    val selected = availableSelection(target, input.seq)
    val option = selected?.let { def.matchingOption(it) }
    if (option != null) return pick(Input.Choose(index, option), def.given(option, selected))
    val pending = world.pending
    val previous = pending.attempt(index)
    val next = previous.copy(tries = previous.tries.inc(), misses = previous.misses.inc())
    world = world.copy(pending = pending.update(index, next))
    emits.add(Emit.ToolMiss(index, pack.offerOptions(index, next.misses)))
    recordInput(input, toolMiss = true)
    return null
}

/** Whether the option alone cannot say which of the declared things the player handed in. */
private fun InteractionDef.names(option: Int): Boolean =
    tool in ToolKinds.argued && options[option].targets.size > ONE_THING

private fun InteractionDef.given(
    option: Int,
    selected: Target,
): Target? {
    if (selected is ClauseTarget) return selected
    if (!names(option)) return null
    val before = options.take(option).sumOf { it.targets.size }
    return Target.Pick(before + options[option].targets.indexOfFirst { it.matches(selected) })
}

/** What was handed in, as the writer declared it, or the paper the player composed. */
internal fun World.given(
    pack: EpisodePack,
    interaction: Int,
): Target? {
    val answer = pending.attempt(interaction).answer as? Target.Pick ?: return pending.attempt(interaction).answer
    return pack.interactions[interaction]
        .options
        .flatMap { it.targets }
        .getOrNull(answer.index)
}

/** Preserve the original flattened numeric references in older journals. */
private inline fun InteractionDef.numberedOption(
    index: Int,
    allowed: (Target) -> Boolean,
): Int? {
    var relative = index
    for ((option, entry) in options.withIndex()) {
        if (relative in entry.targets.indices) return option.takeIf { allowed(entry.targets[relative]) }
        relative -= entry.targets.size
    }
    return null
}

internal fun EpisodePack.choiceDirection(index: Int): JsonObject? {
    if (direction.isEmpty()) return null
    val pc = ops.indexOfFirst { it is Op.Ask && it.interaction == index }
    return direction["choice.$pc"]
}

internal fun EpisodePack.offerOptions(
    index: Int,
    misses: Int,
    elapsedMs: Long = 0L,
): Boolean {
    val kind = interactions.getOrNull(index)?.tool
    val fields = choiceDirection(index)
    if (kind == "compare" && header.release && fields != null && comparisonUnavailable(fields)) return true
    val policy = (fields?.get("optionPolicy") as? JsonPrimitive)?.content
    if (policy != null) return policy == "always"
    val delay = (fields?.get("optionDelayMs") as? JsonPrimitive)?.intOrNull
    if (delay != null) return elapsedMs >= delay
    val configured = (fields?.get("missLimit") as? JsonPrimitive)?.intOrNull
    val cap = configured ?: ToolKinds.missLimit(kind) ?: return false
    return misses >= cap
}

/** A release cannot show diagnostic art. Its list must be usable without deliberately missing first. */
private fun EpisodePack.comparisonUnavailable(fields: JsonObject): Boolean {
    if ((fields["form"] as? JsonPrimitive)?.content != "overlay") return false
    return listOf("earlier", "later").any { key ->
        val asset = (fields[key] as? JsonPrimitive)?.content
        header.assetRefs.none { it.id == asset && it.kind == "image" && !it.placeholder }
    }
}

internal fun InteractionDef.matchingOption(target: Target): Int? =
    options.indexOfFirst { option -> option.targets.any { it.matches(target) } }.takeIf { it in options.indices }

internal fun Execution.availableSelection(
    target: Target,
    seq: Int? = null,
): Target? = if (world.allowsInfo(pack, target)) world.selection(target, seq) else null

internal fun World.selection(
    target: Target,
    seq: Int? = null,
): Target? {
    if (target is Target.Against) return target.withParts { selection(it, seq) }
    if (target is Target.Sequence && target.openTail) return null
    if (target.parts().isNotEmpty()) return target.withParts { selection(it) }
    if (target !is Target.Message) return target.takeIf { seq == null }
    val message = message(target, seq) ?: return null
    return Target.Message(target.thread, message.searchableText())
}

/** First matching delivery in a VM world. The simulator uses the same lookup as a tool submission. */
public fun World.firstMessageSequence(target: Target.Message): Int? = message(target, null)?.seq

private fun World.message(
    target: Target.Message,
    seq: Int?,
): Item.Bubble? {
    val items = threads[target.thread]?.items ?: return null
    val key = Fold.normalize(target.fragment)
    return items.firstOrNull {
        it is Item.Bubble &&
            if (seq != null) it.seq == seq else key.isNotEmpty() && key in Fold.normalize(it.searchableText())
    } as? Item.Bubble
}

private const val ONE_THING = 1
