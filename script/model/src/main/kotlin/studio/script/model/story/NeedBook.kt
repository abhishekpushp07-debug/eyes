package studio.script.model.story

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * How the writer wants the things that play as plain text, `book/needs.toml`. She may leave all of it out: a draft names each
 * thing once with the phase that brings it, and a release waits for all of them.
 */
@Serializable
public data class NeedBook(
    val need: List<Row> = emptyList(),
) {
    /**
     * [what] is copied from the first column of the page of needs. Without [at] it is said of every place in the story, and
     * [at] without [what] means everything that is still open at this line. [by] is who brings it, or who decided [why] nobody does.
     */
    @Serializable
    public data class Row(
        @Words(false) val what: String? = null,
        val met: Met,
        val at: StoryLine? = null,
        @Words(false) val why: String? = null,
        @Words(false) val by: String? = null,
    )

    @Serializable
    public enum class Met {
        /** A binding file says how it plays. */
        @SerialName("binding")
        BINDING,

        /** It waits for its phase, and a release waits with it. */
        @SerialName("later")
        LATER,

        /** It stays plain text for good, and no release asks about it again. It needs a reason with somebody behind it. */
        @SerialName("text")
        TEXT,
    }

    public companion object {
        /** `book/needs.toml`. It is never packed. */
        public val TABLE: StoryTable<NeedBook> = StoryTable("needs", serializer())
    }
}
