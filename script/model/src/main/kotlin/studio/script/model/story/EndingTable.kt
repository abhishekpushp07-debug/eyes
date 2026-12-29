package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList
import studio.script.model.ir.FlagExprSerializer

/** Which facts lead to which ending. Read when the last episode closes, against the flags of the carry. */
@Serializable
@ConsistentCopyVisibility
public data class EndingTable private constructor(
    /** The last episode of the season itself. An epilogue may follow it. */
    val after: Int,
    @Serializable(with = FrozenListSerializer::class)
    val endings: List<Ending>,
) {
    public constructor(after: Int, endings: Collection<Ending>) : this(after, endings.frozenList())

    /** An ending holds when any row of [whenAny] holds. [epilogue] is the episode that is played after it. */
    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    @ConsistentCopyVisibility
    public data class Ending private constructor(
        val id: String,
        val name: String,
        @Serializable(with = Rows::class)
        val whenAny: List<FlagExpr>,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val epilogue: Int? = null,
    ) {
        public constructor(
            id: String,
            name: String,
            whenAny: Collection<FlagExpr>,
            epilogue: Int? = null,
        ) : this(id, name, whenAny.frozenList(), epilogue)

        public fun holds(flags: Set<FlagId>): Boolean = whenAny.any { it.holds(flags) }
    }

    /** Every flag that any row reads. The proof needs no other. */
    public val flags: Set<FlagId> get() = endings.flatMapTo(mutableSetOf()) { row -> row.whenAny.flatMap { it.flags } }

    /** The endings that hold. A sound table gives exactly one for every road; the compiler proves it. */
    public fun matching(flags: Set<FlagId>): List<Ending> = endings.filter { it.holds(flags) }

    /** The one ending of this road, or null when the table is unsound. The player never sees a wrong ending. */
    public fun of(flags: Set<FlagId>): Ending? = matching(flags).singleOrNull()

    public companion object {
        /** The name of this table in a title pack. */
        public const val TABLE: String = "endings"
    }
}

private object Rows : kotlinx.serialization.KSerializer<List<FlagExpr>> by FrozenListSerializer(FlagExprSerializer)
