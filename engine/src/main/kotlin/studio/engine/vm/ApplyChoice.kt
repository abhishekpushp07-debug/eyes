package studio.engine.vm

import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

internal fun Execution.pick(
    input: Input.Choose,
    given: Target? = null,
): String? {
    val index = input.interaction
    val def = open(index) ?: return "Interaction is not open"
    val option = def.options.getOrNull(input.option) ?: return "Option index is out of range"
    if (def.present == Presentation.PROOF) return pickProof(index, option)
    if (given !is ClauseTarget &&
        input.option in world.pending.attempt(index).tried
    ) {
        return "Option has already been used"
    }
    attempt(index, input.option)
    answer(index, input.option, def.retries(option.result) && input.option != pack.unanswered(index), given)
    if (def.present == Presentation.ACTION) offerActionPin(index)
    recordInput(input, option.result)
    return null
}
