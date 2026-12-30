package studio.engine.vm

import studio.engine.world.use
import studio.kernel.PinId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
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
    val pin = evidence(input) ?: return "Pin is not held"
    if (pin in world.pending.attempt(index).pins) return "Pin has already been presented"
    val position = def.fitting(input, pin)
    val result = position?.let { def.options[it].result } ?: ChoiceResult.WRONG
    attempt(index, position, pin)
    world = world.copy(inventory = world.inventory.use(pin, index, result, world.episode.episode))
    recordInput(input, result, proof = true, unlisted = position == null)
    val commit = def.resolve == Resolution.COMMIT
    if (position == null) {
        unlisted(input, commit)
    } else {
        listed(input, position, commit || result == ChoiceResult.RIGHT)
    }
    return null
}

/** A journal says what the pin passed for and where it fell. */
private fun Execution.evidence(input: Input.Present): PinId? =
    if (input.option == null) evidence(input.pin) else input.pin

private fun InteractionDef.fitting(
    input: Input.Present,
    pin: PinId,
): Int? = (input.option ?: options.indexOfFirst { pin in it.pins }).takeIf { it != Input.UNANSWERED }

private fun Execution.listed(
    input: Input.Present,
    position: Int,
    settles: Boolean,
) {
    val index = input.interaction
    if (settles) return answer(index, position, retry = false)
    val option = pack.interactions[index].options[position]
    if (option.result == ChoiceResult.PARTIAL) {
        meterEffects(option)
    } else {
        val anchor = world.pending.attempt(index).anchor
        if (anchor != null && spendPatience(anchor, input)) exhaustedProof = index
    }
    playOutcome(index, position, retry = exhaustedProof == null)
}

private fun Execution.unlisted(
    input: Input.Present,
    commit: Boolean,
) {
    val index = input.interaction
    val anchor = world.pending.attempt(index).anchor ?: return
    val costs = input.option != null || world.proof.unlistedCostsPatience
    val exhausted = !commit && costs && spendPatience(anchor, input)
    brushOff(anchor)
    if (exhausted) {
        val blocking = world.pending.interaction == index
        exhaust(index, anchor)
        if (blocking) advance()
    }
}
