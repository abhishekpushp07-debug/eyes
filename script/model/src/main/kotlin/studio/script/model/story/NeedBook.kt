package studio.script.model.story

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * How the writer wants the things that nobody has built yet, `book/needs.toml`. She may leave all of it out: such a thing
 * plays as plain text, and a release names it with the phase that brings it.
 */
@Serializable
public data class NeedBook(
    val need: List<Row> = emptyList(),
) {
    /** [what] is copied from the first column of the page of needs. Without [at] it is said of every place in the story. */
    @Serializable
    public data class Row(
        @Words(false) val what: String,
        val met: Met,
        val at: StoryLine? = null,
    )

    @Serializable
    public enum class Met {
        /** A binding file says how it plays. */
        @SerialName("binding")
        BINDING,

        /** It waits for its phase. */
        @SerialName("later")
        LATER,

        /** It stays plain text for good, and no release asks about it again. */
        @SerialName("text")
        TEXT,
    }

    public companion object {
        /** `book/needs.toml`. It is never packed. */
        public val TABLE: StoryTable<NeedBook> = StoryTable("needs", serializer())
    }
}
