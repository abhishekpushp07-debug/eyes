package studio.engine.query

import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.Selectors.PinFacts
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.evidenceId
import studio.engine.vm.matchesSource
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

/** Read only the history of a visible card. The recipient is the sender of a revealed proof line. */
internal fun SessionState.pinFacts(
    key: String,
    inventory: Pins,
): PinFacts? {
    if (status != SessionStatus.PLAYING && status != SessionStatus.EPISODE_ENDED) return null
    val held = inventory.held.firstOrNull { it.value == key }
    val id = held ?: inventory.saved.firstOrNull { it.evidenceId.value == key }?.evidenceId ?: return null
    val world = view.raw
    val grant = world.inventory.pins[id]
    val past =
        grant?.usedIn?.map { it.interaction }
            ?: world.pending.attempts.keys.toList()
    val recipients = past.distinct().mapNotNull { index -> recipient(index, id) }
    val current = interaction?.index
    val sent = current != null && id in world.pending.attempt(current).pins
    val time = grant?.let { savedTime(id, it.grantedSeq) }
    return PinFacts(time, recipients.toPersistentList(), sent, current?.let { recipient(it, null) })
}

private fun SessionState.savedTime(
    id: PinId,
    seq: Int,
): String? {
    for (thread in view.raw.cast.threads) {
        val item = row(thread.id, seq) as? Item.PinDrop ?: continue
        if (item.pin == id) return item.at?.let { "${it.date.format()} · ${it.clock.format()}" }
    }
    return null
}

private fun SessionState.recipient(
    index: Int,
    pin: PinId?,
): String? {
    val attempt = view.raw.pending.attempt(index)
    if (pin != null && pin !in attempt.pins) return null
    val anchor = attempt.anchor ?: return null
    val message = row(anchor.thread, anchor.seq ?: return null) as? Item.Bubble ?: return null
    if (anchor.contact != message.from) return null
    return name(message.from)
}

private fun SessionState.name(sender: ContactId): String? = view.raw.cast.contacts.firstOrNull { it.id == sender }?.name

private fun SessionState.row(
    thread: ThreadId,
    seq: Int,
): Item? {
    val rows = view.items(OpContext.InThread(thread))
    return rows.getOrNull(rows.binarySearchBy(seq) { it.seq })
}

internal fun SessionState.matchingOffer(
    thread: ThreadId,
    seq: Int,
): PinId? {
    if (status != SessionStatus.PLAYING || director.locked || director.gate != null) return null
    val bubble = row(thread, seq) as? Item.Bubble ?: return null
    return view.offers.entries.singleOrNull { bubble.matchesSource(thread, it.value.source) }?.key
}
