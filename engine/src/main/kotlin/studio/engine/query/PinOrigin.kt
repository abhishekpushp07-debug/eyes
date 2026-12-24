package studio.engine.query

import studio.engine.query.Selectors.PinOrigin
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.matchesSource
import studio.engine.vm.sourceThread
import studio.engine.world.Item
import studio.kernel.PinId
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext

internal fun SessionState.pinOrigin(id: PinId): PinOrigin? {
    if (status != SessionStatus.PLAYING && status != SessionStatus.EPISODE_ENDED) return null
    val grant = view.raw.inventory.pins[id] ?: return null
    if (grant.grantedSeq > view.revealed) return null
    val pack = view.pack ?: return null
    if (pack.pins.none { it.id == id }) return null
    val thread = sourceThread(grant.source) ?: return null
    val label = view.raw.cast.threads.firstOrNull { it.id == thread }?.title ?: return null
    val row =
        view.items(OpContext.InThread(thread)).singleOrNull {
            it is Item.Bubble && it.seq < grant.grantedSeq && it.matchesSource(thread, grant.source)
        } as? Item.Bubble ?: return null
    val photo = (row.body as? Body.Media)?.takeIf { it.kind == "photo" }?.assets?.firstOrNull()
    val image = photo?.let { asset -> pack.header.assetRefs.firstOrNull { it.id == asset.value && it.kind == "image" } }
    return PinOrigin(thread, label, row.seq, image)
}
