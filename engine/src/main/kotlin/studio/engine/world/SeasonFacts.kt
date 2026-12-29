@file:UseSerializers(SavedContactId::class, SavedThreadId::class)

package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.engine.save.SavedContactId
import studio.engine.save.SavedList
import studio.engine.save.SavedMap
import studio.engine.save.SavedSet
import studio.engine.save.SavedThreadId
import studio.kernel.ContactId
import studio.kernel.ThreadId

/**
 * What of an evening is still true the next morning: who is in which group, what stood under a name, what a number was
 * called and which conversations there are. It follows from what was revealed to him and from nothing else.
 */
@Serializable
public data class SeasonFacts(
    @Serializable(with = SavedMap::class)
    val members: PersistentMap<
        ThreadId,
        @Serializable(with = SavedList::class)
        PersistentList<ContactId>,
    > = persistentMapOf(),
    @Serializable(with = SavedMap::class)
    val presence: PersistentMap<ContactId, String> = persistentMapOf(),
    @Serializable(with = SavedMap::class)
    val names: PersistentMap<ContactId, String> = persistentMapOf(),
    @Serializable(with = SavedSet::class)
    val threads: PersistentSet<ThreadId> = persistentSetOf(),
)
