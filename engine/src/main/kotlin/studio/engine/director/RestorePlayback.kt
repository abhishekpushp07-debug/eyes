package studio.engine.director

import kotlinx.collections.immutable.toPersistentList
import studio.engine.phone.cameAway
import studio.engine.phone.changeAt
import studio.engine.phone.examined
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.vm.away
import studio.engine.world.Ctx
import studio.script.model.ir.OpContext

internal class Progress(
    var restored: DirectorSnapshot?,
) {
    var completed = restored?.completedEmits ?: START
    var hold = ZERO_MS
    var offset = restored?.elapsedHoldMs ?: ZERO_MS
}

/** Rebuild transient state from the visible prefix only. This path runs once per restore. */
internal fun Playback.rehydrate(step: Step) {
    val world = step.world
    require(current.revealed <= world.seq)
    val places = calls.book.Places(step)
    val view = RevealedWorld(world, current.revealed, pack)
    // A change of phone is silent, so no arrival stands for it.
    val changes =
        ArrayDeque(world.hands.map { it.since }.filter { it <= current.revealed && view.changeAt(it) != null })
    for (event in view.arrivals()) {
        if (changes.firstOrNull()?.let { it < event.item.seq } == true) {
            changes.removeAll { it < event.item.seq }
            calls.layDown()
        }
        if (world.cameAway(event.item.seq)) settle(event.context, event.item) else replay(event, places)
    }
    if (changes.isNotEmpty()) calls.layDown()
    previous = world.lastChange(current.revealed)?.takeIf { it.seq > (previous?.seq ?: START) } ?: previous
    current.scene?.let { scene ->
        val beat = scene.partialBeats.lastOrNull()
        unreadMs = if (beat != null) pacing.readingFor(beat) else previous?.let(::readingAfter) ?: ZERO_MS
    }
    midLock = current.locked && current.lockText != null && current.ending == null
    current =
        current.copy(
            typing = dots.active,
            presence = presence.states,
            call = calls.state,
            callScript = calls.script,
            callPiece = calls.piece,
        )
}

/** Seeded history is visible but never played as an arrival. */
private fun RevealedWorld.arrivals(): List<Emit.ItemAdded> =
    (raw.threads.keys.map { OpContext.InThread(it) } + raw.timelines.keys)
        .flatMap { ctx -> items(ctx).filter { it.seq > START }.map { Emit.ItemAdded(ctx, it) } }
        .sortedBy { it.item.seq }

private fun Playback.replay(
    event: Emit.ItemAdded,
    places: CallBook.Places,
) {
    val (context, item) = event
    dots.reveal(context, item)
    receipts.reveal(context, item, current.pace)
    presence.reveal(context, item, Pace.INSTANT)
    calls.reveal(context, item, current.pace) { places.of(item) }
    previous = item
    passed(context, item)
    lastContext = context
}

internal fun Playback.scheduleEmits(step: Step) {
    val point = progress.restored
    progress.restored = null
    examined = { row -> step.world.examined(pack, row) }
    val lockIndex = point?.displayedLockIndex(step.emits)
    if (point != null) {
        restoreLabels(step, lockIndex?.let { step.emits[it] as Emit.Locked })
        rehydrate(step)
        point.clocks?.let(::restoreClocks)
        restoreHandOver(step)
        resumeCall()
    }
    decide(step)
    val reply = step.proofReply(pack)
    val skip = point?.completedEmits ?: START
    progress.completed = skip
    var context = current.focus ?: step.world.context
    for ((index, event) in step.emits.withIndex()) {
        context = event.contextOr(context)
        if (alreadyPlayed(event, index < skip)) continue
        if (event !is Emit.ItemAdded || !enqueuePassing(step, event.item)) {
            scheduleEvent(event, context, reply, alreadyDisplayed = index == lockIndex)
        }
        queue.add { progress.completed = index.inc() }
    }
}

private fun Emit.contextOr(fallback: Ctx): Ctx =
    when (this) {
        is Emit.ItemAdded -> context
        is Emit.ContextEntered -> context
        else -> fallback
    }

private fun Playback.alreadyPlayed(
    event: Emit,
    complete: Boolean,
): Boolean {
    if (event !is Emit.ItemAdded) return complete
    if (!complete && event.item.seq > current.revealed) return false
    event.pc?.takeUnless { event.item.silent || pack.away(it) != null }?.let { holds.before(pack, it) }
    return true
}

private fun Playback.scheduleEvent(
    event: Emit,
    ctx: Ctx,
    reply: ProofReply?,
    alreadyDisplayed: Boolean,
) {
    when (event) {
        is Emit.ItemAdded -> {
            enqueueItem(event, reply?.takeIf { it.seq == event.item.seq })
        }

        is Emit.Locked -> {
            if (!alreadyDisplayed) enqueueLastRing()
            enqueueLock(event, alreadyDisplayed)
        }

        is Emit.Held -> {
            enqueueSilence(ctx, event.storyMinutes)
        }

        else -> {
            return
        }
    }
}

private const val START = 0

/** Refresh displayed labels on a text-only update, without storing a second copy of the script. */
private fun Playback.restoreLabels(
    step: Step,
    lock: Emit.Locked?,
) {
    val items = step.emits.filterIsInstance<Emit.ItemAdded>()
    val pending = legacyReply(items)
    val match = pending?.let { current.notices.lastIndexOf(it.copy(seq = null, preview = "")) }
    val labels =
        current.notices.mapIndexed { index, old ->
            when {
                old.preview.isNotEmpty() -> old
                old.seq != null -> refreshNumbered(old, items)
                old.sender == null && old.kind == NoticeKind.MESSAGE -> title.inputNotice(old.context)
                pending != null && index == match -> pending
                else -> old
            }
        }
    current =
        current.copy(
            notices = labels.toPersistentList(),
            lockText = current.lockText?.ifEmpty { lock?.text.orEmpty() },
            ending = current.ending?.let { EpisodeEnding(it.text.ifEmpty { lock?.text.orEmpty() }) },
        )
}

private fun Playback.refreshNumbered(
    old: Notice,
    items: List<Emit.ItemAdded>,
): Notice {
    val event = items.firstOrNull { it.context == old.context && it.item.seq == old.seq } ?: return old
    return title.notice(old.context, event.item)
}

/** A numbered preview already owns the next row. Only a focus wait can identify a legacy reply. */
private fun Playback.legacyReply(items: List<Emit.ItemAdded>): Notice? {
    val notices = current.notices
    if (progress.offset > ZERO_MS || notices.none { it.seq == null && it.preview.isEmpty() }) return null
    val next = current.revealed.toLong().inc()
    if (notices.any { it.seq?.toLong() == next }) return null
    val event = items.firstOrNull { it.item.seq.toLong() == next } ?: return null
    if (calls.book.onTheLine(event.context) != null) return null
    if (!attention(event).waitForFocus) return null
    return title.notice(event.context, event.item)
}
