package studio.engine.director

import kotlinx.collections.immutable.toPersistentList
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Ctx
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
    midLock = current.locked && current.lockText != null && current.ending == null
    current = current.copy(typing = dots.active, presence = presence.states)
}

internal fun Playback.scheduleEmits(step: Step) {
    val point = progress.restored
    progress.restored = null
    if (point != null) {
        restoreLabels(step)
        rehydrate(step.world)
    }
    val reply = step.proofReply(pack)
    val skip = point?.completedEmits ?: START
    progress.completed = skip
    var context = current.focus ?: step.world.context
    for ((index, event) in step.emits.withIndex()) {
        context = event.contextOr(context)
        if (alreadyPlayed(event, index < skip)) continue
        scheduleEvent(event, context, reply)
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
) {
    when (event) {
        is Emit.ItemAdded -> enqueueItem(event, reply?.takeIf { it.seq == event.item.seq })
        is Emit.Locked -> enqueueLock(event)
        is Emit.Held -> enqueueSilence(ctx, event.storyMinutes)
        else -> return
    }
}

private const val START = 0

/** Refresh displayed labels on a text-only update, without storing a second copy of the script. */
private fun Playback.restoreLabels(step: Step) {
    val items = step.emits.filterIsInstance<Emit.ItemAdded>()
    val labels =
        current.notices.map { old ->
            val item = items.firstOrNull { it.context == old.context && it.item.seq > current.revealed }
            when {
                old.preview.isNotEmpty() -> old
                item != null -> title.notice(old.context, item.item)
                old.sender == null && old.kind == NoticeKind.MESSAGE -> title.inputNotice(old.context)
                else -> old
            }
        }
    // A mid-episode lock stops the queue before its completion marker. The final lock may already be complete.
    val line =
        if (current.ending == null) {
            step.emits.drop(progress.completed).firstOrNull { it is Emit.Locked } as? Emit.Locked
        } else {
            step.emits.lastOrNull { it is Emit.Locked } as? Emit.Locked
        }
    current =
        current.copy(
            notices = labels.toPersistentList(),
            lockText = current.lockText?.ifEmpty { line?.text.orEmpty() },
            ending = current.ending?.let { EpisodeEnding(it.text.ifEmpty { line?.text.orEmpty() }) },
        )
}
