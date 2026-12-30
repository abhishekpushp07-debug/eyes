package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import studio.script.model.FrozenListSerializer

/**
 * A speech: a run of ordinary questions, one for each of the [breaths]. The options with the same label are the same point.
 * With a [paper] it can be read again when it is over.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class Speech(
    @Words val name: String,
    @Serializable(with = FrozenListSerializer::class)
    val breaths: List<StoryLine>,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val paper: Statement.Paper? = null,
)

/** Table `speeches` of an episode: one [Speech] by its id. A picture table: without it the questions are asked as cards. */
public object Speeches {
    public val TABLE: StoryTable<Map<String, Speech>> =
        StoryTable("speeches", MapSerializer(String.serializer(), Speech.serializer()), picture = true)
}
