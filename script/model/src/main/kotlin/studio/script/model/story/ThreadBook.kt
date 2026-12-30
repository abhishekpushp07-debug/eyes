package studio.script.model.story

import kotlinx.serialization.Serializable

/** What the story promises, `book/threads.toml`. The compiler gives each episode its part of it as [Threads]. */
@Serializable
public data class ThreadBook(
    val thread: List<Row> = emptyList(),
) {
    /** Without [words] a thread is the writer's alone: it stands in the report and in no pack. */
    @Serializable
    public data class Row(
        @property:Words(false)
        val id: String,
        val made: Moment,
        val kept: List<Moment> = emptyList(),
        @property:Words
        val words: String? = null,
    ) {
        init {
            require(id.isNotBlank()) { "A thread needs a name" }
        }
    }

    public companion object {
        /** `book/threads.toml`. It is never packed. */
        public val TABLE: StoryTable<ThreadBook> = StoryTable("threads", serializer())
    }
}
