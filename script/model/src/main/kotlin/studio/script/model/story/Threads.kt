package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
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
     * Any mark of [opens] makes it, any mark of [closes] keeps it. Every episode carries its own part and nothing that comes
     * later: [words], the writer's own out of the script, stand where the promise is made, and [id] joins the parts.
     */
    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    @ConsistentCopyVisibility
    public data class Promise private constructor(
        val id: String,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val words: String? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        val opens: List<Mark> = emptyList(),
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        val closes: List<Mark> = emptyList(),
    ) {
        public constructor(
            id: String,
            words: String? = null,
            opens: Collection<Mark> = emptyList(),
            closes: Collection<Mark> = emptyList(),
        ) : this(id, words, opens.frozenList(), closes.frozenList())
    }

    public companion object {
        /** This table in an episode pack. It changes only what the case file says. */
        public val TABLE: StoryTable<Threads> = StoryTable("threads", serializer(), picture = true)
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
