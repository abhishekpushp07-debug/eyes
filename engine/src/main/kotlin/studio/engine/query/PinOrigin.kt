package studio.engine.query

import studio.engine.director.RevealedWorld
import studio.engine.edit.messageBehind
import studio.engine.field.keptPicture
import studio.engine.query.Selectors.PinOrigin
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.matchesSource
import studio.engine.vm.playerEvidence
import studio.engine.vm.sourceThread
import studio.engine.world.Item
import studio.engine.world.PinState
import studio.engine.world.PlayerPin
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext

internal fun SessionState.pinOrigin(id: PinId): PinOrigin? {
    if (status != SessionStatus.PLAYING && status != SessionStatus.EPISODE_ENDED) return null
    val bookmark = playerEvidence(id.value)
    return if (bookmark != null) savedOrigin(bookmark) else grantedOrigin(id)
}

private fun SessionState.grantedOrigin(id: PinId): PinOrigin? {
    val grant = view.raw.inventory.pins[id] ?: return null
    if (grant.grantedSeq > view.revealed) return null
    val pack = view.pack ?: return null
    if (pack.pins.none { it.id == id }) return null
    val thread = sourceThread(grant.source) ?: return null
    val label = sourceLabel(thread) ?: return null
    val row = sourceBubble(thread, grant) ?: return null
    return PinOrigin(thread, label, row.seq, pack.preview(row.body))
}

private fun SessionState.savedOrigin(saved: PlayerPin): PinOrigin? {
    if (saved.episode != episode.episode) return null
    if (saved !in view.raw.inventory.playerPins || saved.seq > view.revealed) return null
    val context = OpContext.InThread(saved.thread)
    val rows = view.items(context)
    val row = rows.getOrNull(rows.binarySearchBy(saved.seq) { it.seq }) ?: return null
    // A picture he took himself says where and when, and not to whom he spoke before.
    val taken = keptPicture(saved)
    val label = taken?.label?.ifEmpty { null } ?: sourceLabel(saved.thread) ?: return null
    val image = (taken?.body ?: (row as? Item.Bubble)?.body)?.let { view.pack?.preview(it) }
    return PinOrigin(saved.thread, label, view.messageBehind(context, saved.seq) ?: saved.seq, image)
}

/** Never pass a private contact label to the board, its filter, or the picker. */
internal fun SessionState.sourceLabel(id: ThreadId): String? = view.sourceLabel(id)

internal fun RevealedWorld.sourceLabel(id: ThreadId): String? {
    val cast = raw.cast
    val thread = cast.threads.firstOrNull { it.id == id } ?: return null
    val anonymous =
        when (thread.kind) {
            ThreadKind.UNKNOWN_NUMBER -> {
                true
            }

            ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.ARCHIVE, ThreadKind.CALL -> {
                cast.contacts.any { it.kind == ContactKind.UNKNOWN_NUMBER && it.id in thread.members }
            }

            ThreadKind.APP, ThreadKind.GROUP -> {
                false
            }
        }
    return if (anonymous) ANONYMOUS else thread.title
}

/** The name that his phone shows for somebody. The writer's name of an unknown number stays in the cast. */
internal fun Cast.shownName(id: ContactId): String? {
    val contact = contacts.firstOrNull { it.id == id } ?: return null
    return if (contact.kind == ContactKind.UNKNOWN_NUMBER) ANONYMOUS else contact.name
}

internal const val ANONYMOUS = "••••"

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
