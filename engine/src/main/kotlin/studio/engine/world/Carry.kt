@file:UseSerializers(
    SavedCardId::class,
    SavedContactId::class,
    SavedFlagId::class,
    SavedMeterId::class,
    SavedPhoneId::class,
    SavedThreadId::class,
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
import studio.engine.save.SavedPhoneId
import studio.engine.save.SavedSet
import studio.engine.save.SavedThreadId
import studio.kernel.CardId
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.PhoneId
import studio.kernel.PinId
import studio.kernel.ThreadId

@Serializable
public data class CardKey(
    val series: CardId,
    val n: Int,
)

@Suppress("LongParameterList")
@Serializable
@OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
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
    /** Null after an evening that was finished before there were such facts. */
    @IntroducedAt("1.1")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val facts: SeasonFacts? = null,
) {
    /**
     * What the player last saw of people and chats, for the next episode to begin with. The first four are the contract of
     * Book 2. What stands at the top belongs to the first phone, or to a title that is one phone: a name learned on one
     * phone is not known on another.
     */
    @Serializable
    public data class SeasonFacts(
        /** Who is in each chat. A group whose last member left stays, with nobody in it. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedMap::class)
        val members: PersistentMap<
            ThreadId,
            @Serializable(with = SavedList::class)
            PersistentList<ContactId>,
        > =
            persistentMapOf(),
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedMap::class)
        val presence: PersistentMap<ContactId, String> = persistentMapOf(),
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedMap::class)
        val names: PersistentMap<ContactId, String> = persistentMapOf(),
        /** The chats that exist for him. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedSet::class)
        val threads: PersistentSet<ThreadId> = persistentSetOf(),
        /** The same for each further phone of the title. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedMap::class)
        val phones: PersistentMap<PhoneId, SeasonFacts> = persistentMapOf(),
    )
}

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
) {
    public val flags: PersistentSet<FlagId> get() = carry.flags
}

/** Results expose persistent snapshots. The episode's timeline is deliberately absent. */
internal val Carry.pins: PersistentMap<PinId, PinState> get() = inventory.pins
internal val Carry.playerPins: PersistentSet<PlayerPin> get() = inventory.playerPins

internal val EpisodeResult.inputs: Int get() = stats.inputs
internal val EpisodeResult.wrongAttempts: Int get() = stats.wrong
internal val EpisodeResult.hints: Int get() = stats.hints
