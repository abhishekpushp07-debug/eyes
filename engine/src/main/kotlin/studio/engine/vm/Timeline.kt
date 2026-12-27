package studio.engine.vm

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.world.Cursor
import studio.engine.world.Item
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.engine.world.append
import studio.engine.world.storyTime
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext

internal fun World.recordItem(
    item: Item,
    next: Cursor,
): World {
    require(item.seq == nextSeq)
    val instant = item.storyTime ?: clock
    val thread = (context as? OpContext.InThread)?.id
    if (thread != null) {
        val current =
            threads[thread] ?: ThreadState(
                members =
                    cast.threads
                        .firstOrNull { it.id == thread }
                        ?.members
                        .orEmpty()
                        .toPersistentSet(),
            )
        val updated = threads.putting(thread, current.append(item))
        return copy(threads = updated, seq = item.seq, clock = instant, cursor = next)
    }
    val items = timelines[context] ?: persistentListOf()
    val updated = timelines.putting(context, items.adding(item))
    return copy(timelines = updated, seq = item.seq, clock = instant, cursor = next)
}

/** After waiting(), only plain main-line deliveries with no intervening expiry can share one thread update. */
internal fun Execution.historyLines(limit: Int): Int {
    val pc = world.cursor.pc
    if (!canGroupLines(pc, limit)) return NONE
    val thread = (world.context as? OpContext.InThread)?.id ?: return NONE
    val current = world.threads[thread] ?: return NONE
    require(current.items.isEmpty() || current.items.last().seq < world.nextSeq)
    val items = current.items.builder()
    var clock = world.clock
    var count = NONE
    while (count < limit) {
        val line = incoming(pc + count) ?: break
        require(knownSpeaker(line))
        count++
        val item = line.message(world.seq + count, clock)
        items.add(item)
        clock = item.storyTime ?: clock
    }
    val threads = world.threads.putting(thread, current.copy(items = items.build()))
    world = world.copy(cursor = Cursor(pc + count), threads = threads, seq = world.seq + count, clock = clock)
    return count
}

private fun Execution.canGroupLines(
    pc: Int,
    limit: Int,
): Boolean =
    limit >= PAIR &&
        world.cursor.frame == null &&
        world.seq <= Int.MAX_VALUE - limit &&
        incoming(pc) != null &&
        incoming(pc.inc()) != null &&
        world.pending.optional.isEmpty() &&
        world.pending.offers.isEmpty()

private fun Execution.incoming(pc: Int): Op.Say? {
    val line = pack.ops.getOrNull(pc) as? Op.Say ?: return null
    return line.takeUnless { waitsForSend(it) }
}

private const val NONE = 0
private const val PAIR = 2
