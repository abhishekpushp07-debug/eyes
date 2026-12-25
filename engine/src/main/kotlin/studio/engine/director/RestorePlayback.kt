package studio.engine.director

import kotlinx.collections.immutable.toPersistentList
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ir.OpContext

internal class Progress(
    var restored: DirectorSnapshot?,
) {
    var completed = restored?.completedEmits ?: START
    var hold = ZERO_MS
    var offset = restored?.elapsedHoldMs ?: ZERO_MS
}

/** Rebuild transient state from the visible prefix only. This path runs once per restore. */
internal fun Playback.rehydrate(world: World) {
    require(current.revealed <= world.seq)
    val visible = RevealedWorld(world, current.revealed, pack)
    val contexts = world.threads.keys.map { OpContext.InThread(it) } + world.timelines.keys
    val events = contexts.flatMap { ctx -> visible.items(ctx).map { Emit.ItemAdded(ctx, it) } }
    for ((context, item) in events.sortedBy { it.item.seq }) {
        dots.reveal(context, item)
        receipts.reveal(context, item, current.pace)
        presence.reveal(context, item, Pace.INSTANT)
        previous = item
        lastContext = context
    }
    current.scene?.let { scene ->
        val beat = scene.partialBeats.lastOrNull()
        unreadMs = if (beat != null) pacing.readingFor(beat) else previous?.let(::readingAfter) ?: ZERO_MS
    }
    midLock = current.locked && current.lockText != null && current.ending == null
    current = current.copy(typing = dots.active, presence = presence.states)
}

internal fun Playback.scheduleEmits(step: Step) {
    val point = progress.restored
    progress.restored = null
    val lockIndex = point?.displayedLockIndex(step.emits)
    if (point != null) {
        restoreLabels(step, lockIndex?.let { step.emits[it] as Emit.Locked })
        restoreLines(step)
        rehydrate(step.world)
    }
    val reply = step.proofReply(pack)
    val skip = point?.completedEmits ?: START
    progress.completed = skip
    var context = current.focus ?: step.world.context
    for ((index, event) in step.emits.withIndex()) {
        context = event.contextOr(context)
        if (alreadyPlayed(event, index < skip)) continue
        scheduleEvent(event, context, reply, alreadyDisplayed = index == lockIndex)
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
    event.pc?.let { holds.before(pack, it) }
    return true
}

private fun Playback.scheduleEvent(
    event: Emit,
    ctx: Ctx,
    reply: ProofReply?,
    alreadyDisplayed: Boolean,
) {
    when (event) {
        is Emit.ItemAdded -> enqueueItem(event, reply?.takeIf { it.seq == event.item.seq })
        is Emit.Locked -> enqueueLock(event, alreadyDisplayed)
        is Emit.Held -> enqueueSilence(ctx, event.storyMinutes)
        else -> return
    }
}

private const val START = 0
private const val LAST = 1

/** The lines that were read of an unfinished narration stand on the page again before the first wait. */
private fun Playback.restoreLines(step: Step) {
    val scene = current.scene ?: return
    val next = step.emits.filterIsInstance<Emit.ItemAdded>().firstOrNull { it.item.seq == current.revealed.inc() }
    val beats = (next?.item as? Item.Narration)?.beats.takeIf { next?.context == OpContext.InScene }.orEmpty()
    val read = beats.dropLast(LAST).take(scene.linesRead).toPersistentList()
    current = current.copy(scene = scene.copy(partialBeats = read, linesRead = START))
}

/** Refresh displayed labels on a text-only update, without storing a second copy of the script. */
private fun Playback.restoreLabels(
    step: Step,
    lock: Emit.Locked?,
) {
    val items = step.emits.filterIsInstance<Emit.ItemAdded>()
    val labels =
        current.notices.map { old ->
            if (old.preview.isNotEmpty()) return@map old
            if (old.seq == null && old.sender == null && old.kind == NoticeKind.MESSAGE) {
                return@map title.inputNotice(old.context)
            }
            // A blank label can belong to a delivered row. Only legacy notices lack an occurrence.
            val seq = old.seq ?: current.revealed.inc()
            val event = items.firstOrNull { it.context == old.context && it.item.seq == seq } ?: return@map old
            title.notice(old.context, event.item)
        }
    current =
        current.copy(
            notices = labels.toPersistentList(),
            lockText = current.lockText?.ifEmpty { lock?.text.orEmpty() },
            ending = current.ending?.let { EpisodeEnding(it.text.ifEmpty { lock?.text.orEmpty() }) },
        )
}
