package studio.engine.world

import studio.engine.vm.recordItem

/** A thread can have gaps in the episode sequence when other contexts receive items. */
internal fun ThreadState.append(item: Item): ThreadState {
    require(items.isEmpty() || items.last().seq < item.seq)
    return ThreadState(items.adding(item), members, online, lastSeen)
}

internal fun World.append(
    item: Item,
    next: Cursor = cursor,
): World = recordItem(item, next)
