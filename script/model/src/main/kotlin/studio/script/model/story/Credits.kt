package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList

/** Who made it, as the title's own words. No name of a person or a source ever stands in code. */
@Serializable
@ConsistentCopyVisibility
public data class Credits private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val sections: List<Section>,
) {
    public constructor(sections: Collection<Section>) : this(sections.frozenList())

    @Serializable
    @ConsistentCopyVisibility
    public data class Section private constructor(
        val title: String,
        @Serializable(with = FrozenListSerializer::class)
        val lines: List<Line>,
    ) {
        public constructor(title: String, lines: Collection<Line>) : this(title, lines.frozenList())
    }

    /** [name] did [role]. [rights] is the line a voice, a piece of music or a picture must carry. */
    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    public data class Line(
        val name: String,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val role: String? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val rights: String? = null,
    )

    public companion object {
        /** This table in the packs from the last episode on: a name here would tell who is still to come. */
        public val TABLE: StoryTable<Credits> = StoryTable("credits", serializer(), picture = true)
    }
}
