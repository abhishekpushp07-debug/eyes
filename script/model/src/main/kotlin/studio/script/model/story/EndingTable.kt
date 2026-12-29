@file:OptIn(ExperimentalSerializationApi::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.EncodeDefault.Mode.NEVER
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import studio.kernel.EndingId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.model.EndingIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList
import studio.script.model.ir.FlagExprSerializer

/**
 * Which facts lead to which ending. Read when the episode [after] closes, against the flags he carries and the questions
 * he settled. A meter is not read: nobody could prove such a table. With an [epilogue] one more episode follows.
 */
@Serializable
@ConsistentCopyVisibility
public data class EndingTable private constructor(
    /** The last episode of the season itself. */
    val after: Int,
    @Serializable(with = FrozenListSerializer::class)
    val endings: List<Ending>,
    @EncodeDefault(NEVER)
    val epilogue: Boolean = false,
    @EncodeDefault(NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val turns: List<Turn> = emptyList(),
) {
    public constructor(
        after: Int,
        endings: Collection<Ending>,
        epilogue: Boolean = false,
        turns: Collection<Turn> = emptyList(),
    ) : this(after, endings.frozenList(), epilogue, turns.frozenList())

    /** An ending holds when any row of [whenAny] holds. */
    @Serializable
    @ConsistentCopyVisibility
    public data class Ending private constructor(
        @Serializable(with = EndingIdSerializer::class)
        val id: EndingId,
        val name: String,
        @Serializable(with = FrozenListSerializer::class)
        val whenAny: List<Row>,
    ) {
        public constructor(id: EndingId, name: String, whenAny: Collection<Row>) : this(id, name, whenAny.frozenList())
    }

    /** Holds when [flags] hold and every choice of [chose] was made. An empty row always holds. */
    @Serializable
    @ConsistentCopyVisibility
    public data class Row private constructor(
        @EncodeDefault(NEVER)
        @Serializable(with = FlagExprSerializer::class)
        val flags: FlagExpr? = null,
        @EncodeDefault(NEVER)
        @Serializable(with = FrozenListSerializer::class)
        val chose: List<Settled> = emptyList(),
    ) {
        public constructor(flags: FlagExpr? = null, chose: Collection<Settled> = emptyList()) :
            this(flags, chose.frozenList())

        public fun holds(
            flags: Set<FlagId>,
            settled: Set<Settled>,
        ): Boolean = this.flags?.holds(flags) != false && settled.containsAll(chose)
    }

    /** The option by which the player settled a question. */
    @Serializable
    public data class Settled(
        val episode: Int,
        val interaction: Int,
        val option: Int,
    )

    /** A question after which the season goes on differently, and in how many ways. */
    @Serializable
    public data class Turn(
        val episode: Int,
        val interaction: Int,
        val roads: Int,
    )

    /** Everything any row reads. The proof has to watch nothing else. */
    public val flags: Set<FlagId> get() = rows.flatMapTo(mutableSetOf()) { it.flags?.flags.orEmpty() }
    public val chose: Set<Settled> get() = rows.flatMapTo(mutableSetOf(), Row::chose)
    private val rows get() = endings.flatMap(Ending::whenAny)

    /** The endings that hold. A sound table gives exactly one for every road; the compiler proves it. */
    public fun matching(
        flags: Set<FlagId>,
        settled: Set<Settled>,
    ): List<Ending> = endings.filter { ending -> ending.whenAny.any { it.holds(flags, settled) } }

    /** The one ending of this road, or null when the table is unsound. The player never sees a wrong ending. */
    public fun of(
        flags: Set<FlagId>,
        settled: Set<Settled>,
    ): Ending? = matching(flags, settled).singleOrNull()

    public companion object {
        /** This table in the packs from [after] on. No earlier episode knows that there are several ends. */
        public val TABLE: StoryTable<EndingTable> = StoryTable("endings", serializer(), picture = true)
    }
}
