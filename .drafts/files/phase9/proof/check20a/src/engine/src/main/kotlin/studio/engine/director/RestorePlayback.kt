package studio.engine.director

import studio.engine.vm.Emit
import studio.engine.vm.Step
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
        previous = item
        lastContext = context
    }
    midLock = current.locked && current.lockText != null && current.ending == null
    current = current.copy(typing = dots.active)
}

internal fun Playback.scheduleEmits(step: Step) {
    val point = progress.restored
    progress.restored = null
    if (point != null) rehydrate(step.world)
    val skip = point?.completedEmits ?: START
    progress.completed = skip
    var context = current.focus ?: step.world.context
    for ((index, event) in step.emits.withIndex()) {
        if (event is Emit.ContextEntered) context = event.context
        if (event is Emit.ItemAdded) context = event.context
        if (index < skip || (event is Emit.ItemAdded && event.item.seq <= current.revealed)) {
            if (event is Emit.ItemAdded) event.pc?.let { holds.before(pack, it) }
            continue
        }
        scheduleEvent(event, context)
        queue.add { progress.completed = index.inc() }
    }
}

private fun Playback.scheduleEvent(
    event: Emit,
    ctx: studio.engine.world.Ctx,
) {
    when (event) {
        is Emit.ItemAdded -> enqueueItem(event)
        is Emit.Locked -> enqueueLock(event)
        is Emit.Held -> enqueueSilence(ctx, event.storyMinutes)
        else -> return
    }
}

private const val START = 0
