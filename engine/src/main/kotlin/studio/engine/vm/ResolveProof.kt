package studio.engine.vm

import studio.engine.world.use
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** The list fallback obeys exactly the same possession and reuse checks as Present. */
internal fun Execution.pickProof(
    index: Int,
    option: OptionDef,
): String? {
    val shown = world.pending.attempt(index).pins
    val pin = option.pins.firstOrNull { it in world.inventory && it !in shown } ?: return "No available proof"
    return present(Input.Present(index, pin))
}

internal fun Execution.present(input: Input.Present): String? {
    val index = input.interaction
    val def = open(index) ?: return "Interaction is not open"
    if (def.present != Presentation.PROOF) return "No proof is requested"
    val pin = evidence(input.pin) ?: return "Pin is not held"
    if (pin in world.pending.attempt(index).pins) return "Pin has already been presented"
    val position = def.options.indices.firstOrNull { pin in def.options[it].pins }
    val result = position?.let { def.options[it].result } ?: ChoiceResult.WRONG
    attempt(index, position, pin)
    world = world.copy(inventory = world.inventory.use(pin, index, result, world.episode.episode))
    recordInput(input, result, proof = true, unlisted = position == null)
    val commit = def.resolve == Resolution.COMMIT
    if (position == null) {
        unlisted(index, commit)
    } else {
        listed(index, position, commit || result == ChoiceResult.RIGHT)
    }
    return null
}

private fun Execution.listed(
    index: Int,
    position: Int,
    settles: Boolean,
) {
    if (settles) return answer(index, position, retry = false)
    val option = pack.interactions[index].options[position]
    val anchor = world.pending.attempt(index).anchor
    val partial = option.result == ChoiceResult.PARTIAL
    if (partial) meterEffects(option)
    val spent = !partial && anchor != null && spendPatience(anchor)
    if (spent || wallsIn(index)) exhaustedProof = index
    playOutcome(index, position, retry = exhaustedProof == null)
}

private fun Execution.unlisted(
    index: Int,
    commit: Boolean,
) {
    val anchor = world.pending.attempt(index).anchor
    val spent = anchor != null && !commit && world.proof.unlistedCostsPatience && spendPatience(anchor)
    if (anchor != null) brushOff(anchor)
    if (spent || wallsIn(index)) {
        val blocking = world.pending.interaction == index
        exhaust(index, anchor)
        if (blocking) advance()
    }
}
