package studio.script.model.story

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialInfo
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import studio.kernel.SeasonId

/**
 * One line of the script: instruction [pc] of episode [episode]. The writer points at it with the line's own words, as in
 * every binding: `message(anna, 14.05, "Where")`, `pin(P07)`, `event("Call")` or the start of a question. In a file of the
 * whole title the episode stands in front, `e2 pin(P07)`, and with more than one season `s2 e1 pin(P07)`.
 *
 * Episodes are counted anew in every season, so a line without its [season] would mean two places.
 */
@Serializable(with = StoryLineSerializer::class)
public data class StoryLine(
    val season: SeasonId,
    val episode: Int,
    val pc: Int,
)

/** For the writer and the checks only. The compiler reads it and leaves it out of the pack, so it needs a default. */
@OptIn(ExperimentalSerializationApi::class)
@SerialInfo
@Target(AnnotationTarget.PROPERTY)
public annotation class WriterOnly

internal object StoryLineSerializer : KSerializer<StoryLine> {
    override val descriptor = PrimitiveSerialDescriptor("studio.story.StoryLine", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: StoryLine,
    ) = encoder.encodeString("${value.season}/${value.episode}:${value.pc}")

    override fun deserialize(decoder: Decoder): StoryLine {
        val raw = decoder.decodeString()
        val season = SeasonId.of(raw.substringBefore('/')).getOrNull()
        val episode = raw.substringAfter('/').substringBefore(':').toIntOrNull()
        val pc = raw.substringAfter(':', "").toIntOrNull()
        if (season == null || episode == null ||
            pc == null
        ) {
            throw SerializationException("Expected a line of the script")
        }
        return StoryLine(season, episode, pc)
    }
}
