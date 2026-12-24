package studio.engine.query

import studio.engine.query.Selectors.PinOrigin
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.matchesSource
import studio.engine.vm.sourceThread
import studio.engine.world.Item
import studio.engine.world.PinState
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext

internal fun SessionState.pinOrigin(id: PinId): PinOrigin? {
    if (status != SessionStatus.PLAYING && status != SessionStatus.EPISODE_ENDED) return null
    val grant = view.raw.inventory.pins[id] ?: return null
    if (grant.grantedSeq > view.revealed) return null
    val pack = view.pack ?: return null
    if (pack.pins.none { it.id == id }) return null
    val thread = sourceThread(grant.source) ?: return null
    val label =
        view.raw.cast.threads
            .firstOrNull { it.id == thread }
            ?.title ?: return null
    val row = sourceBubble(thread, grant) ?: return null
    return PinOrigin(thread, label, row.seq, pack.preview(row.body))
}

private fun SessionState.sourceBubble(
    thread: ThreadId,
    grant: PinState,
): Item.Bubble? =
    view.items(OpContext.InThread(thread)).singleOrNull {
        it is Item.Bubble && it.seq < grant.grantedSeq && it.matchesSource(thread, grant.source)
    } as? Item.Bubble

private fun EpisodePack.preview(body: Body): AssetRef? {
    val media = body as? Body.Media ?: return null
    if (media.kind != "photo") return null
    val image = media.assets.firstOrNull() ?: return null
    return header.assetRefs.firstOrNull { it.id == image.value && it.kind == "image" && !it.placeholder }
}
