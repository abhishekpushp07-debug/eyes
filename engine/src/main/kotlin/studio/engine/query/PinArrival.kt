package studio.engine.query

import studio.engine.session.SessionState
import studio.engine.session.SessionState.PinArrival
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.kernel.PinId
import studio.script.model.ir.OpContext

internal fun SessionState.visibleArrival(id: PinId): PinArrival? {
    if (status != SessionStatus.PLAYING || director.locked || director.gate != null) return null
    val grant = view.raw.inventory.pins[id] ?: return null
    if (grant.grantedSeq > view.revealed) return null
    val contexts =
        view.raw.threads.keys
            .asSequence()
            .map { OpContext.InThread(it) } +
            view.raw.timelines.keys
                .asSequence()
    for (context in contexts) {
        val rows = view.items(context)
        val item = rows.getOrNull(rows.binarySearchBy(grant.grantedSeq) { it.seq }) as? Item.PinDrop ?: continue
        if (item.pin != id) return null
        val group =
            view.pack
                ?.infoPages
                ?.singleOrNull { grant.source == "info(${it.thread.value})" }
                ?.thread
        val visible = group?.takeIf { key -> view.pack?.let { view.raw.infoAt(it, key, view.revealed) } != null }
        return PinArrival(rows, item, visible)
    }
    return null
}
