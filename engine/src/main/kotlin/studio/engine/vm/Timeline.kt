package studio.engine.vm

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.world.Cursor
import studio.engine.world.Item
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.engine.world.append
import studio.engine.world.storyTime
import studio.kernel.StoryInstant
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

/** Only the first line may be a validated send. A hold consumes one instruction without a row. */
internal fun Execution.historyLines(
    limit: Int,
    sent: Op.Say?,
): Int {
    val pc = world.cursor.pc
    if (!canGroupLines(pc, limit, sent)) return NONE
    val thread = (world.context as? OpContext.InThread)?.id ?: return NONE
    val current = world.threads[thread] ?: return NONE
    require(current.items.isEmpty() || current.items.last().seq < world.nextSeq)
    val items = current.items.builder()
    var clock = world.clock
    var seq = world.seq
    var count = NONE
    while (count < limit) {
        val op = delivery(pc + count, sent) ?: break
        story?.play(pc + count)
        val item = historyItem(op, seq.inc(), clock)
        if (item != null) {
            story?.row(item, pc + count)
            seq = item.seq
            items.add(item)
            clock = item.storyTime ?: clock
        }
        count++
    }
    val threads = world.threads.putting(thread, current.copy(items = items.build()))
    world = world.copy(cursor = Cursor(pc + count), threads = threads, seq = seq, clock = clock)
    return count
}

private fun Execution.historyItem(
    op: Op,
    seq: Int,
    clock: StoryInstant?,
): Item? =
    when (op) {
        is Op.Say -> {
            require(knownSpeaker(op))
            op.message(seq, clock)
        }

        is Op.Narrate -> {
            narration(op, seq, clock)
        }

        is Op.Hold -> {
            null
        }

        else -> {
            error("Expected a history delivery")
        }
    }

private fun Execution.canGroupLines(
    pc: Int,
    limit: Int,
    sent: Op.Say?,
): Boolean =
    limit >= PAIR &&
        world.cursor.frame == null &&
        world.seq <= Int.MAX_VALUE - limit &&
        delivery(pc, sent)?.takeUnless { it is Op.Hold } != null &&
        delivery(pc.inc()) != null &&
        world.pending.optional.isEmpty() &&
        world.pending.offers.isEmpty()

private fun Execution.delivery(
    pc: Int,
    sent: Op.Say? = null,
): Op? {
    if (sent != null && pc == world.cursor.pc) return sent
    if (elsewhere || pack.away(pc) != null) return null
    return when (val op = pack.ops.getOrNull(pc)) {
        is Op.Say -> op.takeUnless { waitsForSend(it) }
        is Op.Narrate, is Op.Hold -> op
        else -> null
    }
}

private const val NONE = 0
private const val PAIR = 2
