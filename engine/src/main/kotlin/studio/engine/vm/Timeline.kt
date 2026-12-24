package studio.engine.vm

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.world.Item
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.engine.world.append
import studio.engine.world.storyTime
import studio.script.model.ir.OpContext

internal fun World.recordItem(item: Item): World {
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
        return copy(threads = threads.putting(thread, current.append(item)), seq = item.seq, clock = instant)
    }
    val items = timelines[context] ?: persistentListOf()
    return copy(timelines = timelines.putting(context, items.adding(item)), seq = item.seq, clock = instant)
}
