package studio.script.model.story

import kotlinx.serialization.Serializable

/** What the writer puts under a seal, `book/case.toml`. The compiler turns it into the [CaseTable] of each episode. */
@Serializable
public data class SealBook(
    val seal: List<Row> = emptyList(),
) {
    /** The reply to the question [at] is put away unread until the story comes to one of the lines [opens]. */
    @Serializable
    public data class Row(
        @Words(false) val id: String,
        val at: StoryLine,
        val opens: List<StoryLine>,
    ) {
        init {
            require(id.isNotBlank()) { "A seal needs a name" }
            require(opens.isNotEmpty()) { "A seal needs a line at which it opens" }
        }
    }

    public companion object {
        /** `book/case.toml`. It is never packed. */
        public val TABLE: StoryTable<SealBook> = StoryTable("case", serializer())
    }
}
