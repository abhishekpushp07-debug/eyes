package studio.engine.vm

import studio.engine.world.ProofAnchor
import studio.script.model.LexKeys

/** Fork once per speaker, then rotate independently without drawing from the main stream. */
internal fun Execution.brushOff(anchor: ProofAnchor) {
    val id = anchor.contact
    val lines =
        world.cast.contacts
            .firstOrNull { it.id == id }
            ?.brushOffs
            .orEmpty()
    if (lines.isEmpty()) return proofReply(anchor, null, LexKeys.PROOF_BRUSHOFF_DEFAULT)
    val position =
        world.brushOffsets[id] ?: world.rng
            .fork(id.value)
            .nextInt(lines.size)
            .first
    val next = position.inc() % lines.size
    world = world.copy(brushOffsets = world.brushOffsets.putting(id, next))
    proofReply(anchor, lines[position], LexKeys.PROOF_BRUSHOFF_DEFAULT)
}
