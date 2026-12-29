@file:UseSerializers(
    ContactIdSerializer::class,
    FactIdSerializer::class,
    FlagExprSerializer::class,
    InstantSerializer::class,
    ThreadIdSerializer::class,
)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ContactIdSerializer
import studio.script.model.FactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.ThreadIdSerializer
import studio.script.model.frozenList
import studio.script.model.ir.FlagExprSerializer
import studio.script.model.ir.InstantSerializer

/**
 * One person came to know one fact. A message makes one row for everybody who can read it, watchers included, so the
 * ledger never has to guess.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Suppress("LongParameterList")
public data class Told(
    val fact: FactId,
    val to: ContactId,
    /** Rows with the same mark carried the same words. Two marks for one fact are two versions of it. */
    val wording: String,
    /** The op that carried it. For an answer of the player, the op of the question. */
    val at: Int,
    /** Only if the player took this option of it. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val option: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val given: FlagExpr? = null,
    /** Nobody told him: he found it out. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val by: ContactId? = null,
    /** Null when it was spoken face to face and stands on no phone. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val on: ThreadId? = null,
    /** The rule by which he read along. The teller does not know of it. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val watch: String? = null,
)

/** At this op somebody does or says what only the fact explains. What the fact is, and whether it is true, never travels. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class Acted(
    val fact: FactId,
    val who: ContactId,
    val at: Int,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val given: FlagExpr? = null,
)

/** Who had a thing, or who had an eye on it, from when to when. [until] is null while he still has it. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class Held(
    val thing: String,
    val by: ContactId,
    val from: StoryInstant,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val until: StoryInstant? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val given: FlagExpr? = null,
)

/** Minutes for which nobody answers. */
public data class Unheld(
    val thing: String,
    val from: StoryInstant,
    val until: StoryInstant,
)

/**
 * The time between the first and the last row of [thing] that no row covers, whichever order the rows came in. A row with
 * a condition counts only in a world whose [flags] meet it.
 */
public fun List<Held>.gaps(
    thing: String,
    flags: Set<FlagId> = emptySet(),
): List<Unheld> {
    val rows = filter { it.thing == thing && it.given?.holds(flags) != false }.sortedBy { it.from }
    var end = rows.firstOrNull()?.from
    return buildList {
        for (row in rows) {
            val covered = end ?: return@buildList
            if (row.from > covered) add(Unheld(thing, covered, row.from))
            end = row.until?.let { maxOf(it, covered) }
        }
    }
}

/** Who was told, who had the thing, who was looking, who acted. The table travels in the pack under [NAME]. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@ConsistentCopyVisibility
public data class LedgerTable private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val told: List<Told>,
    @Serializable(with = FrozenListSerializer::class)
    val held: List<Held>,
    @Serializable(with = FrozenListSerializer::class)
    val watched: List<Held>,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val acted: List<Acted> = emptyList(),
) {
    public constructor(
        told: Collection<Told> = emptyList(),
        held: Collection<Held> = emptyList(),
        watched: Collection<Held> = emptyList(),
        acted: Collection<Acted> = emptyList(),
    ) : this(told.frozenList(), held.frozenList(), watched.frozenList(), acted.frozenList())

    public companion object {
        public const val NAME: String = "ledger"
        public val TABLE: StoryTable<LedgerTable> = StoryTable(NAME, serializer())

        /** A line of the script by which somebody learns a fact without a message: fields `fact`, `who`, `wording`. */
        public const val FACT_LEARNED: String = "fact.learned"
    }
}
