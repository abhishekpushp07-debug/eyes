package studio.script.compiler.bind

import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OutcomePoint
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** Build required frames from the emitted program, independently of the supplied timeline facts. */
internal fun LockStageBinding.resolveLowered(
    items: List<Item>,
    file: BindingFile,
    boundaries: Map<SourceRef, LockBoundary>,
    ops: List<Op>,
    interactions: List<InteractionDef>,
    returns: Map<OutcomeExit, LockBoundary>,
    eventKind: (String) -> String?,
): LockStageBinding.Result<SourceRef> =
    programLocks(items, file, boundaries, ops, interactions, returns, eventKind).source

internal data class ProgramLocks(
    val source: LockStageBinding.Result<SourceRef>,
    val outcomes: Map<OutcomePoint, Long>,
)

internal fun LockStageBinding.programLocks(
    items: List<Item>,
    file: BindingFile,
    boundaries: Map<SourceRef, LockBoundary>,
    ops: List<Op>,
    interactions: List<InteractionDef>,
    returns: Map<OutcomeExit, LockBoundary>,
    eventKind: (String) -> String?,
): ProgramLocks {
    val choices = items.filterIsInstance<Item.Choice>()
    val asks = ops.indices.filter { ops[it] is Op.Ask }
    val exits = mutableMapOf<SourceRef, Set<OutcomeExit>>()
    if (choices.size == interactions.size && asks.size == interactions.size &&
        asks.withIndex().all { (index, pc) -> ops[pc] == Op.Ask(index) }
    ) {
        for ((index, choice) in choices.withIndex()) {
            val def = interactions[index]
            if (def.prompt != choice.prompt || def.options.size != choice.options.size) continue
            for ((ordinal, option) in choice.options.withIndex()) {
                val lowered = def.options[ordinal]
                if (lowered.label != option.label || lowered.result.name != option.result.name) continue
                val last = lowered.outcome.lastIndex
                if (last < 0 || asks[index] >= ops.lastIndex) continue
                val range = def.resumeRange(asks[index], ops.size, lowered.result)
                if (range.isEmpty() || range.last - range.first >= returns.size) continue
                exits[option.ref] = range.mapTo(mutableSetOf()) {
                    OutcomeExit(choice.ref, ordinal, last, it)
                }
            }
        }
    }
    val source = resolve(items, file, boundaries, exits, returns, eventKind)
    val points = mutableMapOf<OutcomePoint, Long>()
    for ((index, choice) in choices.withIndex()) {
        for (option in choice.options) {
            val delay = source.locks[option.ref] ?: continue
            for (exit in exits[option.ref].orEmpty()) {
                points[OutcomePoint(index, exit.option, exit.lastIndex, exit.resumePc)] = delay
            }
        }
    }
    return ProgramLocks(source, points.toMap())
}

private fun InteractionDef.resumeRange(pc: Int, size: Int, result: ChoiceResult): IntRange {
    if (resolve == Resolution.OPTIONAL) {
        // Expiry precedes dispatch. Include even unproved stops to avoid losing a late answer.
        val end = closesAt ?: size
        return if (end in (pc + 1)..size) (pc + 1) until end else IntRange.EMPTY
    }
    // A timeout can commit a retryable answer. Exhausted proof can also advance.
    val retry = when {
        present == Presentation.PROOF -> resolve != Resolution.COMMIT && result != ChoiceResult.RIGHT
        else -> resolve == Resolution.RETRY && result == ChoiceResult.WRONG
    }
    return (if (retry) pc else pc + 1)..(pc + 1)
}
