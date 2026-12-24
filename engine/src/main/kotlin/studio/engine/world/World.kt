@file:UseSerializers(
    SavedCardId::class,
    SavedContactId::class,
    SavedFlagId::class,
    SavedMeterId::class,
    SavedPinId::class,
    SavedSeasonId::class,
    SavedThreadId::class,
    SavedTitleId::class,
)

package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.engine.save.SavedCardId
import studio.engine.save.SavedContactId
import studio.engine.save.SavedFlagId
import studio.engine.save.SavedList
import studio.engine.save.SavedMap
import studio.engine.save.SavedMeterId
import studio.engine.save.SavedPinId
import studio.engine.save.SavedSeasonId
import studio.engine.save.SavedSet
import studio.engine.save.SavedThreadId
import studio.engine.save.SavedTitleId
import studio.kernel.CardId
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.ProblemCode
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.MeterDef
import studio.script.model.ProofRules
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

public typealias Ctx = OpContext

public enum class Status { RUNNING, ENDED, FAULTED }

@Serializable
public data class EpisodeKey(
    val title: TitleId,
    val season: SeasonId,
    val episode: Int,
)

@ConsistentCopyVisibility
public data class Cursor internal constructor(
    val pc: Int = 0,
    internal val frame: OutcomeFrame? = null,
)

internal data class OutcomeFrame(
    val interaction: Int,
    val option: Int,
    val index: Int = 0,
)

@Serializable
public data class CardKey(
    val series: CardId,
    val n: Int,
)

/** Bank indices in blank order. Only the aggregate score is disclosed. */
internal data class PageResult(
    val correct: Int,
    val total: Int,
    val values: PersistentList<Int> = persistentListOf(),
) {
    public val correctCount: Int get() = correct
}

public data class EngineFault(
    val code: ProblemCode,
    val opIndex: Int,
    val message: String,
)

public data class PinOffer(
    val source: String? = null,
    val until: Int? = null,
)

@Serializable
internal data class PinUse(
    val interaction: Int,
    @get:JvmSynthetic internal val result: ChoiceResult,
    val episode: Int,
) {
    override fun toString(): String = "PinUse(interaction=$interaction, episode=$episode)"
}

@Serializable
public data class PlayerPin(
    val thread: ThreadId,
    val seq: Int,
    val episode: Int,
)

@Serializable
@ConsistentCopyVisibility
public data class PinState internal constructor(
    val grantedSeq: Int,
    val source: String? = null,
    @Serializable(with = SavedList::class)
    internal val usedIn: PersistentList<PinUse> = persistentListOf(),
)

@Serializable
public data class Inventory(
    @Serializable(with = SavedMap::class)
    val pins: PersistentMap<PinId, PinState> = persistentMapOf(),
    @Serializable(with = SavedSet::class)
    val playerPins: PersistentSet<PlayerPin> = persistentSetOf(),
) {
    public operator fun contains(pin: PinId): Boolean = pin in pins
}

public data class ThreadState(
    val items: PersistentList<Item> = persistentListOf(),
    val members: PersistentSet<ContactId> = persistentSetOf(),
    val online: PersistentSet<ContactId> = persistentSetOf(),
    val lastSeen: PersistentMap<ContactId, StoryInstant> = persistentMapOf(),
)

@Suppress("LongParameterList")
@Serializable
public data class Stats(
    val inputs: Int = 0,
    val sends: Int = 0,
    val choices: Int = 0,
    val wrong: Int = 0,
    val proofsRight: Int = 0,
    val proofsPartial: Int = 0,
    val proofsWrong: Int = 0,
    val unlistedPins: Int = 0,
    val toolMisses: Int = 0,
    val hints: Int = 0,
    val pinsHeld: Int = 0,
    @Serializable(with = SavedMap::class)
    val attempts: PersistentMap<Int, Int> = persistentMapOf(),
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
public data class EpisodeResult(
    val carry: Carry,
    val stats: Stats,
    @Serializable(with = SavedList::class)
    val attempts: PersistentList<InteractionRecord> = persistentListOf(),
    val playSeconds: Long = 0L,
    val journalHash: Long = 0L,
    val replay: Replay = Replay(),
) {
    public val flags: PersistentSet<FlagId> get() = carry.flags
}

/** The compiled cast and rules are immutable episode constants. Mutable builders never escape start. */
@ConsistentCopyVisibility
@Suppress("LongParameterList")
public data class World internal constructor(
    val episode: EpisodeKey,
    val cast: Cast,
    val player: ContactId,
    internal val proof: ProofRules,
    internal val lexicon: PersistentMap<String, String>,
    val showActions: Boolean,
    internal val meterDefs: PersistentMap<MeterId, MeterDef>,
    val flags: PersistentSet<FlagId>,
    val meters: PersistentMap<MeterId, Int>,
    val inventory: Inventory,
    val threads: PersistentMap<ThreadId, ThreadState>,
    internal val patience: PersistentMap<ContactId, Int>,
    internal val cards: PersistentSet<CardKey>,
    internal val counters: Stats,
    internal val rng: Rng,
    internal val brushOffsets: PersistentMap<ContactId, Int> = persistentMapOf(),
    val cursor: Cursor = Cursor(),
    internal val context: Ctx = OpContext.InScene,
    internal val scene: PlaceId? = null,
    internal val clock: StoryInstant? = null,
    internal val timelines: PersistentMap<Ctx, PersistentList<Item>> = persistentMapOf(),
    val seq: Int = 0,
    val pending: Pending = Pending(),
    internal val pages: PersistentMap<Int, PageResult> = persistentMapOf(),
    internal val stats: Stats = Stats(pinsHeld = inventory.pins.size),
    val status: Status = Status.RUNNING,
    val result: EpisodeResult? = null,
    internal val fault: EngineFault? = null,
    internal val lastGood: World? = null,
) {
    internal val nextSeq: Int get() = seq.inc()

    internal fun finish(): EpisodeResult {
        val remaining = if (proof.resetEachEpisode) persistentMapOf() else patience
        return EpisodeResult(Carry(flags, inventory, meters, cards, totals(), remaining), stats, pending.records())
    }

    private fun totals(): Stats =
        Stats(
            inputs = counters.inputs + stats.inputs,
            sends = counters.sends + stats.sends,
            choices = counters.choices + stats.choices,
            wrong = counters.wrong + stats.wrong,
            proofsRight = counters.proofsRight + stats.proofsRight,
            proofsPartial = counters.proofsPartial + stats.proofsPartial,
            proofsWrong = counters.proofsWrong + stats.proofsWrong,
            unlistedPins = counters.unlistedPins + stats.unlistedPins,
            toolMisses = counters.toolMisses + stats.toolMisses,
            hints = counters.hints + stats.hints,
            pinsHeld = inventory.pins.size,
        )

    public companion object {
        public fun start(
            title: TitlePack,
            pack: EpisodePack,
            carry: Carry = Carry(),
            seed: Long = 0L,
        ): World {
            val manifest = title.manifest
            val cast = title.cast
            val player = cast.contacts.first { it.kind == ContactKind.ME }.id
            val definitions = manifest.meters.associateBy { it.id }.toPersistentMap()
            val meters = definitions.mapValues { (id, def) -> def.clamp(carry.meters[id] ?: def.start) }
            val threads =
                cast.threads.filter { it.preexisting }.associate { def ->
                    def.id to ThreadState(members = def.members.toPersistentSet())
                }
            val proof = manifest.proof
            val patience =
                cast.contacts.associate { contact ->
                    val carried = carry.patience[contact.id]?.takeUnless { proof.resetEachEpisode }
                    contact.id to (carried ?: proof.patience).coerceAtLeast(NONE)
                }
            val header = pack.header
            return World(
                episode = EpisodeKey(header.title, header.season, header.episode),
                cast = cast,
                player = player,
                proof = proof,
                lexicon = title.lexicon.toPersistentMap(),
                showActions = manifest.showActions,
                meterDefs = definitions,
                flags = carry.flags,
                meters = meters.toPersistentMap(),
                inventory = carry.inventory,
                threads = threads.toPersistentMap(),
                patience = patience.toPersistentMap(),
                cards = carry.cards,
                counters = carry.counters,
                rng = Rng(seed),
            )
        }

        private const val NONE = 0
    }
}
