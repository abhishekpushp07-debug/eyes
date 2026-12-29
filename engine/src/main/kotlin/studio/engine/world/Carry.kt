@file:UseSerializers(
    SavedCardId::class,
    SavedContactId::class,
    SavedFlagId::class,
    SavedMeterId::class,
)

package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.engine.save.SavedCardId
import studio.engine.save.SavedContactId
import studio.engine.save.SavedFlagId
import studio.engine.save.SavedList
import studio.engine.save.SavedMap
import studio.engine.save.SavedMeterId
import studio.engine.save.SavedSet
import studio.kernel.CardId
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.PinId

@Serializable
public data class CardKey(
    val series: CardId,
    val n: Int,
)

@Suppress("LongParameterList")
@Serializable
public data class Carry(
    @Serializable(with = SavedSet::class)
    val flags: PersistentSet<FlagId> = persistentSetOf(),
    val inventory: Inventory = Inventory(),
    @Serializable(with = SavedMap::class)
    val meters: PersistentMap<MeterId, Int> = persistentMapOf(),
    @Serializable(with = SavedSet::class)
    val cards: PersistentSet<CardKey> = persistentSetOf(),
    val counters: Stats = Stats(),
    @Serializable(with = SavedMap::class)
    val patience: PersistentMap<ContactId, Int> = persistentMapOf(),
)

@Serializable
@Suppress("LongParameterList")
@OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
public data class EpisodeResult(
    val carry: Carry,
    val stats: Stats,
    @Serializable(with = SavedList::class)
    val attempts: PersistentList<InteractionRecord> = persistentListOf(),
    val playSeconds: Long = 0L,
    val journalHash: Long = 0L,
    val replay: Replay = Replay(),
    /** The structure of the edition in which he played it, so that he can look back at it after a correction. */
    @IntroducedAt("1.1")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val edition: String = "",
    /** Null for an evening that was finished before there were such facts. */
    @IntroducedAt("1.2")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val facts: SeasonFacts? = null,
) {
    public val flags: PersistentSet<FlagId> get() = carry.flags
}

/** Results expose persistent snapshots. The episode's timeline is deliberately absent. */
internal val Carry.pins: PersistentMap<PinId, PinState> get() = inventory.pins
internal val Carry.playerPins: PersistentSet<PlayerPin> get() = inventory.playerPins

internal val EpisodeResult.inputs: Int get() = stats.inputs
internal val EpisodeResult.wrongAttempts: Int get() = stats.wrong
internal val EpisodeResult.hints: Int get() = stats.hints
