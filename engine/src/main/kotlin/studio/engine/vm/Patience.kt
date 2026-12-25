package studio.engine.vm

import studio.engine.world.ProofAnchor
import studio.script.model.LexKeys
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** The caller advances the Ask. Exhaustion does not enter a winning outcome. */
internal fun Execution.checkPatience(
    index: Int,
    def: InteractionDef,
    anchor: ProofAnchor?,
) {
    val spent = anchor != null && def.resolve != Resolution.COMMIT && world.patience[anchor.contact] == NONE
    if (!spent && !wallsIn(index)) return
    exhaust(index, anchor)
    block = null
}

internal fun Execution.spendPatience(anchor: ProofAnchor): Boolean {
    val contact = anchor.contact
    val left = (world.patience[contact] ?: world.proof.patience).dec().coerceAtLeast(NONE)
    world = world.copy(patience = world.patience.putting(contact, left))
    emits.add(Emit.PatienceChanged(contact, left))
    return left == NONE
}

internal fun Execution.exhaust(
    index: Int,
    anchor: ProofAnchor?,
) {
    if (anchor != null) {
        val contact = world.cast.contacts.firstOrNull { it.id == anchor.contact }
        proofReply(anchor, contact?.exhausted, LexKeys.PROOF_EXHAUSTED_DEFAULT)
    }
    close(index, CloseReason.EXHAUSTED)
}

/**
 * A proof that nobody can set aside must not wait for a piece that the player does not have.
 * With nothing left to show it closes as if the patience had run out. Saving more by hand is never required.
 */
internal fun Execution.wallsIn(index: Int): Boolean {
    val def = pack.interactions[index]
    if (def.present != Presentation.PROOF || def.dismissible) return false
    val shown = world.pending.attempt(index).pins
    val saved = world.inventory.playerPins.mapNotNull { evidence(it.evidenceId) }
    return shown.containsAll(world.inventory.pins.keys + saved)
}

private const val NONE = 0
