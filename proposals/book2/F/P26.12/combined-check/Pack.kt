package studio.script.model.ir

import studio.kernel.PinId

class PinRow(val id: PinId)
class EpisodePack(val ops: List<Op>, val interactions: List<InteractionDef>) {
    val pins = emptyList<PinRow>()
    val pages = emptyList<Unit>()
}
