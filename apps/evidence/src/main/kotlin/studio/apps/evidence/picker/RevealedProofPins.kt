package studio.apps.evidence.picker

import studio.engine.query.Pins
import studio.kernel.PinId
import studio.script.model.ir.PinDef

/** Resolve held identifiers only. Offers and ungranted definitions never enter the picker. */
public fun revealedProofPins(
    inventory: Pins,
    episode: String,
    mine: String,
    names: Map<String, String> = emptyMap(),
    grant: (PinId) -> PinDef?,
): List<ProofPin> =
    buildList {
        for (saved in inventory.saved.reversed()) {
            val key = saved.handle()
            add(ProofPin(key, names[key] ?: "$mine ${saved.seq}", mine, player = true))
        }
        for (id in inventory.held.reversed()) {
            val pin = grant(id)?.takeIf { it.id == id }
            add(ProofPin(id.value, pin?.title ?: id.value, episode, pin?.description.orEmpty()))
        }
    }
