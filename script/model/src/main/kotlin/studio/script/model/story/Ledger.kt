@file:UseSerializers(
    AssetIdSerializer::class,
    ContactIdSerializer::class,
    FactIdSerializer::class,
    FlagExprSerializer::class,
    PinSerializer::class,
    ThreadIdSerializer::class,
)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.AssetIdSerializer
import studio.script.model.ContactIdSerializer
import studio.script.model.FactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.ThreadIdSerializer
import studio.script.model.frozenList
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FlagExprSerializer
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinSerializer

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

/** The paper that hangs on a thing the player keeps. */
@Serializable
public data class Label(
    val pin: PinId,
    @Shows(Shows.PAPER)
    val file: AssetId,
)

/** At the question [at] the player asks whose copy of a sentence came back. Only one of [came] is played in each world. */
@Serializable
public data class LeakRow(
    val at: Int,
    val fact: FactId,
    /** The ops that brought it. */
    val came: List<Int>,
)

/**
 * Who had a thing, or who had an eye on it, from when to when. [until] is null while he still has it. This is the truth
 * behind a paper, so it stays with the compiler and its checks: a pack holds the paper and never this.
 */
public data class Held(
    val thing: String,
    val by: ContactId,
    val from: StoryInstant,
    val until: StoryInstant? = null,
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

/**
 * What a pack knows about knowledge. Not in it, because whoever opens a pack could read it: what a fact is about, whether
 * it is a lie, who acts on it, and in which hour nobody answered for a thing.
 */
@Serializable
@ConsistentCopyVisibility
public data class LedgerTable private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val told: List<Told>,
    @Serializable(with = FrozenListSerializer::class)
    val labels: List<Label>,
    @Serializable(with = FrozenListSerializer::class)
    val leaks: List<LeakRow>,
) {
    public constructor(
        told: Collection<Told> = emptyList(),
        labels: Collection<Label> = emptyList(),
        leaks: Collection<LeakRow> = emptyList(),
    ) : this(told.frozenList(), labels.frozenList(), leaks.frozenList())

    public companion object {
        public const val NAME: String = "ledger"

        /** What can be laid side by side. What is right stands in the options, so a mended row leaves a running evening alone. */
        public val TABLE: StoryTable<LedgerTable> = StoryTable(NAME, serializer(), picture = true)
    }
}

/** Where the pack of [reader] has the rows of this register: under its own name, or with the evening it came from. */
public fun FileContent.Log.recordIn(reader: PackHeader): String = origin.record("log", id, reader)

/** The same for the pages of a document. */
public fun FileContent.Document.recordIn(reader: PackHeader): String = origin.record("doc", id, reader)

private fun FileOrigin.record(
    kind: String,
    id: String,
    reader: PackHeader,
): String {
    val here = this == FileOrigin(reader.season, reader.episode)
    return if (here) "$kind.$id" else "$kind.${season.value}.$episode.$id"
}
