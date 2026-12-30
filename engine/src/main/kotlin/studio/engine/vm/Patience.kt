package studio.engine.vm

import studio.engine.world.ProofAnchor
import studio.script.model.LexKeys
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Resolution

/** The caller advances the Ask. Exhaustion does not enter a winning outcome. */
internal fun Execution.checkPatience(
    index: Int,
    def: InteractionDef,
    anchor: ProofAnchor?,
) {
    if (anchor == null || def.resolve == Resolution.COMMIT) return
    if (world.patience[anchor.contact] != NONE) return
    exhaust(index, anchor)
    block = null
}

/** A journal says what was left, because the title may count otherwise by now. */
internal fun Execution.spendPatience(
    anchor: ProofAnchor,
    input: Input.Present,
): Boolean {
    val contact = anchor.contact
    val counted = (world.patience[contact] ?: world.proof.patience).dec().coerceAtLeast(NONE)
    val left = if (input.option == null) counted else input.left ?: return false
    world = world.copy(patience = world.patience.putting(contact, left))
    emits.add(Emit.PatienceChanged(contact, left))
    return left == NONE
}

internal fun Execution.exhaust(
    index: Int,
    anchor: ProofAnchor,
) {
    val contact = world.cast.contacts.firstOrNull { it.id == anchor.contact }
    proofReply(anchor, contact?.exhausted, LexKeys.PROOF_EXHAUSTED_DEFAULT)
    close(index, CloseReason.EXHAUSTED)
}

private const val NONE = 0
