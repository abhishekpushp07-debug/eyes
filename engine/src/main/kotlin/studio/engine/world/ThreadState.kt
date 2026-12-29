package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.vm.recordItem
import studio.kernel.ContactId
import studio.kernel.StoryInstant

public data class ThreadState(
    val items: PersistentList<Item> = persistentListOf(),
    val members: PersistentSet<ContactId> = persistentSetOf(),
    val online: PersistentSet<ContactId> = persistentSetOf(),
    val lastSeen: PersistentMap<ContactId, StoryInstant> = persistentMapOf(),
)

/** A thread can have gaps in the episode sequence when other contexts receive items. */
internal fun ThreadState.append(item: Item): ThreadState {
    require(items.isEmpty() || items.last().seq < item.seq)
    return ThreadState(items.adding(item), members, online, lastSeen)
}

internal fun World.append(
    item: Item,
    next: Cursor = cursor,
): World = recordItem(item, next)
