@file:UseSerializers(ContactIdSerializer::class, FlagSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.script.model.ContactIdSerializer
import studio.script.model.ir.FlagSerializer

/**
 * Whom he may suspect, `book/suspects.toml`. With this file the compiler closes every evening but the last of a season with
 * the question [ask]. He names one of the people he knows by then, or takes [nobody].
 */
@Serializable
public data class SuspectBook(
    @Words val ask: String,
    @Words val nobody: String,
    val suspect: List<Row> = emptyList(),
) {
    init {
        require(
            ask.isNotBlank() && nobody.isNotBlank(),
        ) { "The question and the last thing he can say to it need words" }
    }

    /**
     * Somebody who can be named once [from] has come, and no longer once [until] has. He stands there as [name], or as the
     * player knows him. Naming him sets [flag]. With the message [told] the story says that it was this one, and whoever
     * had named him by then reads there that he said so.
     */
    @Serializable
    @Suppress("LongParameterList") // The six keys of a row.
    public data class Row(
        val contact: ContactId,
        val from: Moment,
        val until: Moment? = null,
        @Words val name: String? = null,
        val flag: FlagId? = null,
        val told: StoryLine? = null,
    )

    public companion object {
        /** `book/suspects.toml`. It is never packed. */
        public val TABLE: StoryTable<SuspectBook> = StoryTable("suspects", serializer())
    }
}

/** The questions of one night in an episode pack. Of several a player comes by one: they differ in whom he knows. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class SuspectTable(
    val nights: List<Night>,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val told: List<Told> = emptyList(),
) {
    /** The message at [pc] says that it was [contact]. */
    @Serializable
    public data class Told(
        val contact: ContactId,
        val pc: Int,
    )

    /** The [people] behind the options of a question, in their order. The option after them is nobody. */
    @Serializable
    public data class Night(
        val interaction: Int,
        val people: List<ContactId>,
    )

    public companion object {
        /** The tool of the question. */
        public const val NIGHT: String = "night"

        public val TABLE: StoryTable<SuspectTable> = StoryTable("suspects", serializer(), picture = true)
    }
}
