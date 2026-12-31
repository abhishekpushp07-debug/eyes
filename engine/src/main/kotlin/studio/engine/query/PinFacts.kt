package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import studio.engine.director.DirectorMode
import studio.engine.query.Selectors.PinFacts
import studio.engine.query.Selectors.ProofChoice
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.choiceDirection
import studio.engine.vm.evidenceId
import studio.engine.vm.matchesSource
import studio.engine.vm.offerOptions
import studio.engine.vm.sourceThread
import studio.engine.world.Attempt
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.ProofRules
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target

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
        grant?.usedIn?.filter { it.episode == episode.episode }?.map { it.interaction }
            ?: world.pending.attempts.keys
                .toList()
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
    return senderName(anchor.thread, message.from)
}

/** Null when the phone shows no name, so that nothing built on it can tell who hides behind a number. */
internal fun SessionState.senderName(
    thread: ThreadId,
    sender: ContactId,
): String? {
    val cast = view.raw.cast
    if (cast.threads.firstOrNull { it.id == thread }?.kind == ThreadKind.UNKNOWN_NUMBER) return null
    return cast.contacts
        .firstOrNull { it.id == sender }
        ?.takeUnless { it.kind == ContactKind.UNKNOWN_NUMBER }
        ?.name
}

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
    return view.offers.entries
        .singleOrNull { bubble.matchesSource(thread, it.value.source) }
        ?.key
}

private fun Pins.id(key: String): PinId? =
    held.firstOrNull { it.value == key } ?: saved.firstOrNull { it.evidenceId.value == key }?.evidenceId

private fun SessionState.readyToAnswer(): Boolean =
    status == SessionStatus.PLAYING && director.mode == DirectorMode.IDLE &&
        !director.locked && director.gate == null && interaction != null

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
    if (id in attempt.pins) return null
    val anchor = revealedAnchor(attempt) ?: return null
    return ProofChoice(index, anchor, recipient(index, null))
}

private fun SessionState.revealedAnchor(attempt: Attempt): AnchorView? {
    if (attempt.presentation != Presentation.PROOF) return null
    val anchor = attempt.anchor ?: return null
    val seq = anchor.seq ?: return null
    val bubble = row(anchor.thread, seq) as? Item.Bubble ?: return null
    if (bubble.from != anchor.contact) return null
    return AnchorView(anchor.thread, seq)
}

internal fun SessionState.comparisonSource(): AnchorView? {
    if (!readyToAnswer()) return null
    val prompt = interaction ?: return null
    if (prompt.present != Presentation.TOOL || prompt.tool != "compare") return null
    val context = view.raw.context as? OpContext.InThread ?: return null
    val line = view.items(context).lastOrNull { it is Item.Bubble } ?: return null
    return AnchorView(context.id, line.seq)
}

/** Even an explicit question override cannot expose options the title disabled. */
private fun SessionState.openProof(index: Int): EpisodePack? {
    val rules = view.raw.proof
    return if (rules.showOptions && rules.hint != ProofRules.Hint.None) revealedProof(index) else null
}

/** Somebody asks for this proof in so many words, says the writer. Then the chat shows at once how he answers. */
public fun SessionState.asksOpenly(index: Int): Boolean {
    val fields = revealedProof(index)?.choiceDirection(index) ?: return false
    return (fields["asked"] as? JsonPrimitive)?.booleanOrNull == true
}

/** The question that he can see, with the line that asks it. */
private fun SessionState.revealedProof(index: Int): EpisodePack? {
    if (!readyToAnswer()) return null
    val pending = view.raw.pending
    if (pending.interaction != index && index !in pending.optional) return null
    val pack = view.pack ?: return null
    if (pack.interactions.getOrNull(index)?.present != Presentation.PROOF) return null
    return pack.takeIf { revealedAnchor(pending.attempt(index)) != null }
}

internal fun SessionState.proofDelay(index: Int): Long? {
    val fields = openProof(index)?.choiceDirection(index) ?: return null
    val value = (fields["optionDelayMs"] as? JsonPrimitive)?.intOrNull ?: return null
    return value.takeIf { it >= FIRST_DELAY_MS }?.toLong()
}

/** Preserve acquisition order, never answer order or result. */
internal fun SessionState.visibleProofOptions(
    index: Int,
    elapsedMs: Long,
): PersistentList<PinId> {
    val pack = openProof(index) ?: return persistentListOf()
    val attempt = view.raw.pending.attempt(index)
    val fields = pack.choiceDirection(index)
    if (fields != null && LIST_RULES.any(fields::containsKey) &&
        !pack.offerOptions(index, attempt.pins.size, elapsedMs)
    ) {
        return persistentListOf()
    }
    val named =
        pack.interactions[index]
            .options
            .filterIndexed { offset, _ -> offset !in attempt.tried }
            .flatMap { it.pins }
            .toSet()
    return visiblePins().held.filter { it in named && it !in attempt.pins }.toPersistentList()
}

private const val FIRST_DELAY_MS = 1
private val LIST_RULES = setOf("optionPolicy", "optionDelayMs", "missLimit")

/** The same held ID or question number can recur after replay or a season change. */
internal fun SessionState.clueScope(): String? {
    if (status != SessionStatus.PLAYING || director.locked || director.gate != null) return null
    if (director.mode != DirectorMode.IDLE || view.revealed != view.raw.seq) return null
    val here = episode
    val ask = interaction
    return "evidence:${here.title.value}:${here.season.value}:${here.episode}:$playback:" +
        "$committedInputs:${ask?.index}:${ask?.tool}"
}

/** Resolve a manual source only after entering the named, preexisting direct chat without message history. */
internal fun SessionState.matchingEarlierGrant(thread: ThreadId): PinId? {
    if (view.offers.isEmpty() || !withoutMessages(thread)) return null
    val entry = view.offers.entries.singleOrNull { sourceThread(it.value.source) == thread } ?: return null
    val pc = view.raw.cursor.pc
    val until = entry.value.until
    if (until != null && pc >= until) return null
    return entry.key.takeIf { openedThroughAction(it, thread) }
}

private fun SessionState.openedThroughAction(
    id: PinId,
    thread: ThreadId,
): Boolean {
    val pack = view.pack ?: return false
    val ask = pack.manualAction(id, view.raw.cursor.pc) ?: return false
    val picked =
        view.raw.pending
            .attempt(ask)
            .settled ?: return false
    val question = pack.interactions.getOrNull(ask) ?: return false
    if (question.present != Presentation.ACTION || question.resolve != Resolution.OPTIONAL) return false
    return Target.Thread(thread) in
        question.options
            .getOrNull(picked)
            ?.targets
            .orEmpty()
}

private fun Item.actionMarker(): Boolean = this is Item.PlayerAction || this is Item.Narration

private fun SessionState.inspecting(focus: OpContext.InThread): Boolean {
    if (status != SessionStatus.PLAYING || director.locked || director.gate != null) return false
    if (director.revealed != view.revealed || director.focus != focus) return false
    return director.mode == DirectorMode.IDLE || director.mode == DirectorMode.WAITING_FOCUS
}

private fun SessionState.withoutMessages(id: ThreadId): Boolean {
    val focus = OpContext.InThread(id)
    if (!inspecting(focus)) return false
    // An optional action can post its own marker and narration before the waiting send resumes.
    if (view.items(focus).any { !it.actionMarker() }) return false
    val thread =
        view.raw.cast.threads
            .singleOrNull { it.id == id } ?: return false
    return thread.preexisting && thread.kind == ThreadKind.CHAT
}

/** Inspect only the executed prefix and require a matching adjacent action and grant. */
private fun EpisodePack.manualAction(
    id: PinId,
    before: Int,
): Int? {
    for (pc in before.coerceAtMost(ops.size).dec() downTo FIRST_GRANT) {
        val grant = ops[pc] as? Op.Grant ?: continue
        if (grant.mode == GrantMode.MANUAL && grant.pin == id) return (ops[pc.dec()] as? Op.Ask)?.interaction
    }
    return null
}

private const val FIRST_GRANT = 1
