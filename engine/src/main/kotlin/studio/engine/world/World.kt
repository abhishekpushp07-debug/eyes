@file:UseSerializers(SavedSeasonId::class, SavedTitleId::class)

package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.engine.phone.Phones
import studio.engine.phone.conversations
import studio.engine.save.SavedSeasonId
import studio.engine.save.SavedTitleId
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.PhoneId
import studio.kernel.PlaceId
import studio.kernel.ProblemCode
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.Lexicons
import studio.script.model.MeterDef
import studio.script.model.ProofRules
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

/** Bank indices in blank order. [signed] holds the wrong words among them. Only the aggregate score is disclosed. */
internal data class PageResult(
    val correct: Int,
    val total: Int,
    val values: PersistentList<Int> = persistentListOf(),
    val signed: PersistentList<String> = persistentListOf(),
) {
    public val correctCount: Int get() = correct
}

public data class EngineFault(
    val code: ProblemCode,
    val opIndex: Int,
    val message: String,
)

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
    /** What stands before a question to open a tool. */
    internal val keywords: PersistentSet<String>,
    internal val meterDefs: PersistentMap<MeterId, MeterDef>,
    val flags: PersistentSet<FlagId>,
    val meters: PersistentMap<MeterId, Int>,
    val inventory: Inventory,
    val threads: PersistentMap<ThreadId, ThreadState>,
    internal val patience: PersistentMap<ContactId, Int>,
    internal val cards: PersistentSet<CardKey>,
    internal val counters: Stats,
    internal val rng: Rng,
    /** What the evenings before this one have left behind. */
    internal val facts: SeasonFacts? = null,
    internal val brushOffsets: PersistentMap<ContactId, Int> = persistentMapOf(),
    val cursor: Cursor = Cursor(),
    internal val context: Ctx = OpContext.InScene,
    internal val scene: PlaceId? = null,
    internal val clock: StoryInstant? = null,
    internal val timelines: PersistentMap<Ctx, PersistentList<Item>> = persistentMapOf(),
    val seq: Int = 0,
    val pending: Pending = Pending(),
    internal val pages: PersistentMap<Int, PageResult> = persistentMapOf(),
    /** On which phone each conversation lies. Empty for a title that is one phone. */
    internal val phones: PersistentMap<ThreadId, PhoneId> = persistentMapOf(),
    /** The changes of phone delivered so far, each one also a row of the story. */
    internal val hands: PersistentList<Phones.Hand> = persistentListOf(),
    /** The rows that came while their phone lay away. They keep their own minutes and never move the clock. */
    internal val away: PersistentList<Int> = persistentListOf(),
    internal val stats: Stats = Stats(pinsHeld = inventory.pins.size),
    val status: Status = Status.RUNNING,
    val result: EpisodeResult? = null,
    internal val fault: EngineFault? = null,
    internal val lastGood: World? = null,
) {
    internal val nextSeq: Int
        get() {
            require(seq < Int.MAX_VALUE)
            return seq.inc()
        }

    internal fun finish(): EpisodeResult {
        val remaining = if (proof.resetEachEpisode) persistentMapOf() else patience
        val carry = Carry(flags, inventory, meters, cards, totals(), remaining, seasonFacts(facts))
        return EpisodeResult(carry, stats, pending.records())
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
            val cast = title.cast.after(carry.facts)
            val player = cast.contacts.first { it.kind == ContactKind.ME }.id
            val definitions = manifest.meters.associateBy { it.id }.toPersistentMap()
            val meters = definitions.mapValues { (id, def) -> def.clamp(carry.meters[id] ?: def.start) }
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
                lexicon = Lexicons.storyWords(title.lexicon).toPersistentMap(),
                showActions = manifest.showActions,
                keywords =
                    manifest.vocab.tools.keys
                        .toPersistentSet(),
                meterDefs = definitions,
                flags = carry.flags,
                meters = meters.toPersistentMap(),
                inventory = carry.inventory,
                threads = title.startingThreads(cast),
                patience = patience.toPersistentMap(),
                cards = carry.cards,
                counters = carry.counters,
                rng = Rng(seed),
                phones = title.conversations(),
                facts = carry.facts,
            )
        }

        private const val NONE = 0
    }
}
