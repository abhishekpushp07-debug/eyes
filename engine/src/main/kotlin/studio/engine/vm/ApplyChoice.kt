package studio.engine.vm

import studio.script.model.ir.Presentation

internal fun Execution.pick(input: Input.Choose): String? {
    val index = input.interaction
    val def = open(index) ?: return "Interaction is not open"
    val option = def.options.getOrNull(input.option) ?: return "Option index is out of range"
    if (def.present == Presentation.PROOF) return pickProof(index, option)
    if (input.option in world.pending.attempt(index).tried) return "Option has already been used"
    attempt(index, input.option)
    answer(index, input.option, def.retries(option.result))
    recordInput(input, option.result)
    return null
}

internal fun Execution.act(target: studio.script.model.ir.Target): String? {
    val pending = world.pending
    val open = listOfNotNull(pending.interaction) + pending.optional
    val index = open.firstOrNull { pack.interactions.getOrNull(it)?.present == Presentation.ACTION }
    return if (index == null) "No action is open" else submit(Input.Submit(index, target))
}
