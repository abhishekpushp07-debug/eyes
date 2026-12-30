package studio.engine.vm

import studio.kernel.Fold
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.asItStands
import studio.script.model.story.PaperTable

/** The thing that a number stands for, counted through all options. What a save calls it is known only to its world. */
public fun InteractionDef.declared(number: Target.Pick): Target? =
    options.flatMap { it.targets }.getOrNull(number.index).takeIf { number.option == null }

/** The option that holds the thing. */
internal fun InteractionDef.optionOf(number: Target.Pick): Int? {
    if (number.option != null) return number.option
    val holders = options.flatMapIndexed { option, entry -> entry.targets.map { option } }
    return holders.getOrNull(number.index)
}

/** Matching is directional. A declaration can be less specific than the selected item, and it accepts itself. */
internal fun Target.matches(submitted: Target): Boolean =
    when (this) {
        is Target.Message -> submitted is Target.Message && contains(submitted)
        is Target.Text -> acceptsText(submitted)
        is Target.Time -> submitted is Target.Time && overlaps(submitted)
        is Target.Against -> acceptsArgument(submitted)
        is Target.Sequence -> submitted is Target.Sequence && inOrder(submitted)
        else -> holdingMatch(submitted)
    }

private fun Target.Against.acceptsArgument(submitted: Target): Boolean =
    submitted is Target.Against &&
        claim == submitted.claim &&
        (provenBy(submitted.target) || target.matches(submitted.target))

/**
 * What he says about two papers owes so many places that say it. He lays down all that he saw: what speaks against his word
 * proves nothing and refuses nothing.
 */
private fun Target.Against.provenBy(laid: Target): Boolean {
    val proof = target as? SetOf ?: return false
    if (claim !in VERDICTS || proof.items.any { it !is Target.Hotspot }) return false
    return laid is SetOf && laid.items.count { it in proof.items } >= proof.enough
}

private fun Target.Text.acceptsText(submitted: Target): Boolean =
    submitted is Target.Text && Fold.tokens(submitted.folded).containsAll(Fold.tokens(folded))

private fun Target.Message.contains(selected: Target.Message): Boolean =
    thread == selected.thread && fragment.asItStands() in selected.fragment.asItStands()

private fun Target.Sequence.inOrder(selected: Target.Sequence): Boolean =
    !selected.openTail &&
        (items.size == selected.items.size || (openTail && items.size < selected.items.size)) &&
        items.indices.all { items[it].matches(selected.items[it]) }

/** View the declared start as minute zero. An overnight selection may touch both copies of the range. */
private fun Target.Time.overlaps(selected: Target.Time): Boolean {
    val span = (to.minuteOfDay - from.minuteOfDay).mod(DAY)
    val start = (selected.from.minuteOfDay - from.minuteOfDay).mod(DAY)
    val duration = (selected.to.minuteOfDay - selected.from.minuteOfDay).mod(DAY)
    if (duration == ZERO) return start <= span
    val end = start + duration
    val inside = (minOf(end, span) - start).coerceAtLeast(ZERO)
    val wrapped = (end - DAY).coerceIn(ZERO, span)
    val overlap = inside + wrapped
    return overlap >= duration - overlap
}

private val VERDICTS = setOf(PaperTable.SAME, PaperTable.APART)
private const val DAY = 1_440
private const val ZERO = 0
