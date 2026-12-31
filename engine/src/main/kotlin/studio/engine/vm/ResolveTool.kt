package studio.engine.vm

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.edit.said
import studio.engine.query.allowsInfo
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.asItStands
import studio.script.model.ir.parts
import studio.script.model.ir.withParts

internal fun Execution.submit(input: Input.Submit): String? {
    val index = input.interaction
    val def = open(index) ?: return "Interaction is not open"
    if (def.present != Presentation.TOOL && def.present != Presentation.ACTION) return "No target is requested"
    val target = input.target
    if (input.option != null) return repeat(input, input.option)
    if (input.saved && !holdsMessage(input)) return "Message is not saved"
    if (target is Target.Pick) return pickNumbered(def, target, index)
    val selected = availableSelection(target, input.seq)
    val option = selected?.let { def.answering(it, world.pending.attempt(index).tried, recorded) } ?: return miss(input)
    return pick(Input.Choose(index, option), world.given(def, option, selected))
}

/** A journal says what came of it, so nothing is looked up again. */
private fun Execution.repeat(
    input: Input.Submit,
    option: Int,
): String? =
    if (option == Input.UNANSWERED) miss(input) else pick(Input.Choose(input.interaction, option), input.target)

private fun Execution.miss(input: Input.Submit): String? {
    val index = input.interaction
    val pending = world.pending
    val previous = pending.attempt(index)
    val next = previous.copy(tries = previous.tries.inc(), misses = previous.misses.inc())
    world = world.copy(pending = pending.update(index, next))
    emits.add(Emit.ToolMiss(index, pack.offerOptions(index, next.misses)))
    recordInput(input, toolMiss = true)
    return null
}

/** Looking the thing up again by its content could find another target that fits as well. */
private fun Execution.pickNumbered(
    def: InteractionDef,
    number: Target.Pick,
    index: Int,
): String? {
    val thing = def.declared(number)
    val option = def.optionOf(number)
    if (thing == null || option == null) return "Target index is out of range"
    // What the writer asks of a paper is no part of the paper that was handed in.
    val given = (thing as? ClauseTarget)?.copy(terms = null) ?: world.named(def, option, thing)
    return pick(Input.Choose(index, option), given)
}

/** Only where the option alone cannot say which of its things the player handed in. */
private fun World.named(
    question: InteractionDef,
    option: Int,
    thing: Target,
    gave: Target? = null,
): Target.Pick? {
    val several = question.tool in ToolKinds.argued && question.options[option].targets.size > ONE_THING
    return if (several) Target.Pick(code(thing, gave), option) else null
}

private fun World.given(
    question: InteractionDef,
    option: Int,
    selected: Target,
): Target? {
    if (selected is ClauseTarget) return selected.copy(terms = null)
    val thing = question.options[option].targets.first { it.matches(selected) }
    val table = selected.table()
    if (table != null && thing.isDeclaration()) return laid(Target.Pick(code(thing), option), table)
    return named(question, option, thing, selected)
}

/** What was handed in, as the writer declared it, or the paper the player composed, or the papers of a case. */
internal fun World.given(
    pack: EpisodePack,
    interaction: Int,
): Target? {
    val answer = pending.attempt(interaction).answer
    return if (answer is Target.Pick) declared(pack, interaction, answer) else answer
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
    if (nothingToTouch(kind, fields)) return true
    val policy = (fields?.get("optionPolicy") as? JsonPrimitive)?.content
    if (policy != null) return policy == "always"
    val delay = (fields?.get("optionDelayMs") as? JsonPrimitive)?.intOrNull
    if (delay != null) return elapsedMs >= delay
    val configured = (fields?.get("missLimit") as? JsonPrimitive)?.intOrNull
    val cap = configured ?: ToolKinds.missLimit(kind) ?: return false
    return misses >= cap
}

/** A clock without a paper, or two pictures that are not there: without its list the player would stand before an empty page. */
private fun EpisodePack.nothingToTouch(
    kind: String?,
    fields: JsonObject?,
): Boolean =
    when (kind) {
        "clock" -> fields?.get("artifact") == null
        "compare" -> header.release && fields != null && comparisonUnavailable(fields)
        else -> false
    }

/** A release cannot show diagnostic art. Its list must be usable without deliberately missing first. */
private fun EpisodePack.comparisonUnavailable(fields: JsonObject): Boolean {
    if ((fields["form"] as? JsonPrimitive)?.content != "overlay") return false
    return listOf("earlier", "later").any { key ->
        val asset = (fields[key] as? JsonPrimitive)?.content
        header.assetRefs.none { it.id == asset && it.kind == "image" && !it.placeholder }
    }
}

/**
 * Hours fit each other nearly on two nights, so the very hours that a writer named go before those that only fit. [early]: a
 * journal without the option knew only what fits, and his evening stands on that.
 */
internal fun InteractionDef.matchingOption(
    target: Target,
    early: Boolean = false,
): Int? {
    val named = options.indexOfFirst { target is Target.Time && !early && target in it.targets }
    if (named in options.indices) return named
    return options.indexOfFirst { option -> option.targets.any { it.matches(target) } }.takeIf { it in options.indices }
}

internal fun Execution.availableSelection(
    target: Target,
    seq: Int? = null,
): Target? = if (world.allowsInfo(pack, target)) world.selection(target, seq) else null

internal fun World.selection(
    target: Target,
    seq: Int? = null,
): Target? {
    if (target is Target.Sequence && target.openTail) return null
    if (target is SetOf) return selectionOf(target)
    if (target.parts().isNotEmpty()) {
        // A row number names the one thing inside. Several things name their rows by their words.
        return target.withParts { selection(it, seq.takeIf { target !is Target.Sequence }) }
    }
    if (target !is Target.Message) return target.takeIf { seq == null }
    val message = message(target, seq) ?: return null
    return message.said()?.let { Target.Message(target.thread, it, message.seq) }
}

private fun World.selectionOf(target: SetOf): Target? {
    val lines = target.items.filterIsInstance<Target.Message>()
    val rows = messageSequences(lines)
    if (rows.size < lines.size) return null
    return target.withParts { selection(it, rows[it] ?: rowInside(it)) }
}

/** The row of the one message that a phrase or a panel is marked in. */
private fun World.rowInside(target: Target): Int? {
    val part = target.parts().singleOrNull() ?: return null
    return if (part is Target.Message) candidates(part).firstOrNull()?.seq else rowInside(part)
}

/**
 * A bubble of its own for each of these messages, for as many as there are bubbles. Two loose parts may both fit the first
 * bubble that holds their words. The simulator hands in a set by the same lookup.
 */
public fun World.messageSequences(targets: List<Target.Message>): PersistentMap<Target, Int> =
    messageSequences(targets, ::candidates)

internal fun messageSequences(
    targets: List<Target.Message>,
    candidates: (Target.Message) -> List<Item>,
): PersistentMap<Target, Int> {
    val rows = pairUp(targets.map { line -> candidates(line).map { it.seq } })
    return rows.mapKeys<_, _, Target> { (index, _) -> targets[index] }.toPersistentMap()
}

internal fun World.candidates(target: Target.Message): List<Item> =
    threads[target.thread]?.items.orEmpty().bubblesOf(target)

/**
 * The rows that [message] may stand for. A piece the player handed in names its own. The writer names a whole bubble, so
 * words that are a whole bubble mean this one and not a longer one around them. A line that gave a message new words
 * counts with them.
 */
internal fun <T : Item> List<T>.bubblesOf(message: Target.Message): List<T> {
    message.row?.let { row -> return filter { it.seq == row && it.said() != null } }
    val key = message.fragment.asItStands().ifEmpty { return emptyList() }
    val fitting = filter { row -> row.said()?.let { key in it.asItStands() } == true }
    return fitting.filter { it.said() == message.fragment }.ifEmpty { fitting }
}

/** First matching delivery in a VM world. The simulator uses the same lookup as a tool submission. */
public fun World.firstMessageSequence(target: Target.Message): Int? = message(target, null)?.seq

private fun World.message(
    target: Target.Message,
    seq: Int?,
): Item? {
    if (seq == null) return candidates(target).firstOrNull()
    return threads[target.thread]?.items?.firstOrNull { it.seq == seq }
}

private const val ONE_THING = 1
