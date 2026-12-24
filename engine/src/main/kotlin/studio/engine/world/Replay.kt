package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable
import studio.engine.save.SavedList

@Serializable
public data class Replay(
    val seed: Long = 0L,
    @Serializable(with = SavedList::class)
    val codes: PersistentList<Int> = persistentListOf(),
)
