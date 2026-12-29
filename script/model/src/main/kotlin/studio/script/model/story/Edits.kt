package studio.script.model.story

import kotlinx.serialization.Serializable
import studio.script.model.FrozenListSerializer

/**
 * The system line [at] changes the message [of]. Its kind says how: [EDITED] brings new words in its field [WORDS],
 * [DELETED] takes the message down.
 */
@Serializable
public data class Edit(
    val at: StoryLine,
    val of: StoryLine,
) {
    public companion object {
        public const val EDITED: String = "msg.edited"
        public const val DELETED: String = "msg.deleted"
        public const val WORDS: String = "text"
    }
}

/** The table `edits` of an episode, one `[[edit]]` for each. A system line that no row names keeps its meaning of before. */
@Serializable
public data class EditTable(
    @Serializable(with = FrozenListSerializer::class)
    val edit: List<Edit> = emptyList(),
) {
    public companion object {
        public val TABLE: StoryTable<EditTable> = StoryTable("edits", serializer(), picture = true)
    }
}
