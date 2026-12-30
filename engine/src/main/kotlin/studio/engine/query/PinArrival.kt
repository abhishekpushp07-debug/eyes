package studio.engine.query

import studio.engine.session.SessionState
import studio.engine.session.SessionState.PinArrival
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

internal fun SessionState.visibleArrival(id: PinId): PinArrival? {
    if (!allowsArrival()) return null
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
        return PinArrival(rows, item, visibleGroup(grant.source))
    }
    return null
}

/** The file that a held pin was taken from, once that file is on this phone. */
public fun TitleSession.pinFile(
    frame: SessionState,
    id: PinId,
): AssetId? {
    val grant = frame.view.raw.inventory.pins[id] ?: return null
    if (grant.grantedSeq > frame.view.revealed) return null
    return revealedFiles(frame)?.files?.singleOrNull { grant.source == "file(${it.id.value})" }?.id
}

private fun SessionState.allowsArrival(): Boolean =
    status == SessionStatus.PLAYING && !director.locked && director.gate == null

private fun SessionState.visibleGroup(source: String?): ThreadId? {
    val pack = view.pack ?: return null
    val page = pack.infoPages.singleOrNull { source == "info(${it.thread.value})" } ?: return null
    return page.thread.takeIf { view.raw.infoAt(pack, it, view.revealed) != null }
}
