package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorMode
import studio.engine.query.Selectors.PinFacts
import studio.engine.query.Selectors.ProofChoice
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.evidenceId
import studio.engine.vm.matchesSource
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

/** Read only the history of a visible card. The recipient is the sender of a revealed proof line. */
internal fun SessionState.pinFacts(
    key: String,
    inventory: Pins,
): PinFacts? {
    if (status != SessionStatus.PLAYING && status != SessionStatus.EPISODE_ENDED) return null
    val id = inventory.id(key) ?: return null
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

private fun Pins.id(key: String): PinId? =
    held.firstOrNull { it.value == key } ?: saved.firstOrNull { it.evidenceId.value == key }?.evidenceId

private fun SessionState.readyToAnswer(): Boolean =
    status == SessionStatus.PLAYING && director.mode == DirectorMode.IDLE && !director.locked && director.gate == null &&
        interaction != null

internal fun SessionState.proofChoices(
    key: String,
    inventory: Pins,
): PersistentList<ProofChoice> {
    if (!readyToAnswer()) return persistentListOf()
    val pin = inventory.id(key) ?: return persistentListOf()
    val pending = view.raw.pending
    val active = listOfNotNull(pending.interaction) + pending.optional
    return active.mapNotNull { proofChoice(it, pin) }.toPersistentList()
}

private fun SessionState.proofChoice(
    index: Int,
    id: PinId,
): ProofChoice? {
    val attempt = view.raw.pending.attempt(index)
    if (attempt.presentation != Presentation.PROOF || id in attempt.pins) return null
    val anchor = attempt.anchor ?: return null
    val seq = anchor.seq ?: return null
    if (row(anchor.thread, seq) !is Item.Bubble) return null
    return ProofChoice(index, AnchorView(anchor.thread, seq), recipient(index, null))
}

internal fun SessionState.comparisonSource(): AnchorView? {
    if (!readyToAnswer()) return null
    val prompt = interaction ?: return null
    if (prompt.present != Presentation.TOOL || prompt.tool != "compare") return null
    val context = view.raw.context as? OpContext.InThread ?: return null
    val line = view.items(context).lastOrNull { it is Item.Bubble } ?: return null
    return AnchorView(context.id, line.seq)
}
