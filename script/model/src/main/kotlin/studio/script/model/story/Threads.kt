package studio.script.model.story

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.kernel.FlagExpr
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList
import studio.script.model.ir.FlagExprSerializer

/** What the story owes the player: each thing it said would come, where it said so, and where it kept its word. */
@Serializable
@ConsistentCopyVisibility
public data class Threads private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val all: List<Promise>,
) {
    public constructor(all: Collection<Promise>) : this(all.frozenList())

    /**
     * Any mark of [opens] makes it, any mark of [closes] keeps it.
     * [words] are the writer's own, quoted from the script, and only they may ever be shown.
     */
    @Serializable
    @ConsistentCopyVisibility
    public data class Promise private constructor(
        val id: String,
        val words: String?,
        @Serializable(with = FrozenListSerializer::class)
        val opens: List<Mark>,
        @Serializable(with = FrozenListSerializer::class)
        val closes: List<Mark>,
    ) {
        public constructor(
            id: String,
            words: String?,
            opens: Collection<Mark>,
            closes: Collection<Mark>,
        ) : this(id, words, opens.frozenList(), closes.frozenList())
    }

    public companion object {
        /** This table in a title pack. */
        public val TABLE: StoryTable<Threads> = StoryTable("threads", serializer())
    }
}

/** A moment the player's own road has passed. Nothing else opens a thread, a seal or an ending. */
@Serializable
public sealed interface Mark {
    /** The operation [op] of [episode] has been revealed to him. */
    @Serializable
    @SerialName("reached")
    public data class Reached(
        val episode: Int,
        val op: Int,
    ) : Mark

    /** His answers so far make [flags] hold. */
    @Serializable
    @SerialName("holds")
    public data class Holds(
        @Serializable(with = FlagExprSerializer::class)
        val flags: FlagExpr,
    ) : Mark
}
