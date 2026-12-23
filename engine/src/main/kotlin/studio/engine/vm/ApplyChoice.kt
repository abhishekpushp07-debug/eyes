package studio.engine.vm

import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Presentation

internal fun Execution.pick(input: Input.Choose): String? {
    val index = input.interaction
    val def = open(index) ?: return "Interaction is not open"
    val option = def.options.getOrNull(input.option) ?: return "Option index is out of range"
    if (def.present == Presentation.PROOF) return pickProof(index, option)
    if (input.option in world.pending.attempt(index).tried) return "Option has already been used"
    attempt(index, input.option)
    answer(index, input.option, def.retries(option.result))
    val miss = def.present == Presentation.TOOL && option.result == ChoiceResult.WRONG
    recordInput(input, option.result, toolMiss = miss)
    return null
}

internal fun Execution.act(target: Int): String? {
    val pending = world.pending
    val open = listOfNotNull(pending.interaction) + pending.optional
    val index = open.firstOrNull { pack.interactions.getOrNull(it)?.present == Presentation.ACTION }
    return if (index == null) "No action is open" else submit(index, target)
}

internal fun Execution.submit(
    index: Int,
    target: Int,
): String? {
    val def = open(index) ?: return "Interaction is not open"
    if (def.present != Presentation.TOOL && def.present != Presentation.ACTION) return "No target is requested"
    var relative = target
    for ((option, entry) in def.options.withIndex()) {
        if (relative in entry.targets.indices) return pick(Input.Choose(index, option))
        relative -= entry.targets.size
    }
    return "Target index is out of range"
}
