package studio.engine.vm

import studio.kernel.Fold
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Target

/** The thing that a number stands for. Null when the script no longer has it. */
public fun InteractionDef.declared(number: Target.Pick): Target? {
    val placed = placed(number) ?: return null
    return options[placed.option ?: return null].targets.getOrNull(placed.index)
}

/** A number that counts through all options, as journals of the first book do, becomes a place inside its option. */
internal fun InteractionDef.placed(number: Target.Pick): Target.Pick? {
    if (number.option != null) return number.takeIf { it.option in options.indices }
    var place = number.index
    for ((option, entry) in options.withIndex()) {
        if (place in entry.targets.indices) return Target.Pick(place, option)
        place -= entry.targets.size
    }
    return null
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
    submitted is Target.Against && claim == submitted.claim && target.matches(submitted.target)

private fun Target.Text.acceptsText(submitted: Target): Boolean =
    submitted is Target.Text && Fold.tokens(submitted.folded).containsAll(Fold.tokens(folded))

private fun Target.Message.contains(selected: Target.Message): Boolean =
    thread == selected.thread && Fold.normalize(fragment) in Fold.normalize(selected.fragment)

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

private const val DAY = 1_440
private const val ZERO = 0
