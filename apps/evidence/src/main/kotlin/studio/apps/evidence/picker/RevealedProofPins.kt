package studio.apps.evidence.picker

import studio.engine.query.Pins
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.script.model.ir.PinDef

/** Resolve held identifiers only. Offers and ungranted definitions never enter the picker. */
public fun revealedProofPins(
    inventory: Pins,
    episode: String,
    mine: String,
    grant: (PinId) -> PinDef?,
): List<ProofPin> =
    buildList {
        for (saved in inventory.saved.reversed()) {
            val key = Input.Present(NO_INTERACTION, saved).pin.value
            add(ProofPin(key, "$mine ${saved.seq}", saved.thread.value, player = true))
        }
        for (id in inventory.held.reversed()) {
            val pin = grant(id)?.takeIf { it.id == id }
            add(ProofPin(id.value, pin?.title ?: id.value, episode, pin?.description.orEmpty()))
        }
    }

private const val NO_INTERACTION = 0
