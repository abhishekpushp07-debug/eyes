package studio.engine.vm

import studio.engine.world.ProofAnchor
import studio.engine.world.outcome
import studio.engine.world.use
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

internal fun Execution.evidence(pin: PinId): PinId? = pin.takeIf { it in world.inventory }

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
    world = world.copy(inventory = world.inventory.use(pin, index, result))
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
    if (option.result == ChoiceResult.PARTIAL) {
        meterEffects(option)
    } else {
        val anchor = world.pending.attempt(index).anchor
        if (anchor != null && spendPatience(anchor)) exhaust(index)
    }
    playerLine(option)
    val cursor = world.cursor.outcome(pack, index, position)
    world = world.copy(cursor = if (open(index) == null) cursor else cursor.copy(pc = world.cursor.pc))
}

private fun Execution.unlisted(
    index: Int,
    commit: Boolean,
) {
    val anchor = world.pending.attempt(index).anchor ?: return
    val exhausted = !commit && world.proof.unlistedCostsPatience && spendPatience(anchor)
    brushOff(anchor)
    if (exhausted) {
        val blocking = world.pending.interaction == index
        exhaust(index)
        if (blocking) advance()
    }
}

private fun Execution.spendPatience(anchor: ProofAnchor): Boolean {
    val contact = anchor.contact
    val left = (world.patience[contact] ?: world.proof.patience).dec().coerceAtLeast(NONE)
    world = world.copy(patience = world.patience.putting(contact, left))
    emits.add(Emit.PatienceChanged(contact, left))
    return left == NONE
}

private fun Execution.exhaust(index: Int) {
    close(index, CloseReason.EXHAUSTED)
}

private fun Execution.brushOff(anchor: ProofAnchor) {
    val contact = world.cast.contacts.firstOrNull { it.id == anchor.contact }
    proofReply(anchor, contact?.brushOffs?.firstOrNull(), LexKeys.PROOF_BRUSHOFF_DEFAULT)
}

private const val NONE = 0
