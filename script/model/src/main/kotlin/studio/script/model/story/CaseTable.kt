package studio.script.model.story

import kotlinx.serialization.Serializable
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList

/** The sealed answers of one episode. What a case stands on lives in the targets of its own options. */
@Serializable
@ConsistentCopyVisibility
public data class CaseTable private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val seals: List<Seal>,
) {
    public constructor(seals: Collection<Seal>) : this(seals.frozenList())

    /**
     * The answer to [interaction] is put away unread: nobody says whether it was right until a mark of [opens]
     * is passed, perhaps many episodes later. Then the player reads his own words with their day.
     */
    @Serializable
    @ConsistentCopyVisibility
    public data class Seal private constructor(
        val id: String,
        val interaction: Int,
        @Serializable(with = FrozenListSerializer::class)
        val opens: List<Mark>,
    ) {
        public constructor(id: String, interaction: Int, opens: Collection<Mark>) :
            this(id, interaction, opens.frozenList())
    }

    public companion object {
        /** The tool of the question with which he opens an envelope. It has one option and stands before the line that opens it. */
        public const val ENVELOPE: String = "envelope"

        /** Not a picture: a seal stands between a question and what the story says to it, so a new one tells another evening. */
        public val TABLE: StoryTable<CaseTable> = StoryTable("cases", serializer())
    }
}
