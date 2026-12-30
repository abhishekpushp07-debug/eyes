@file:UseSerializers(FileName::class, DayAndTime::class)

package studio.script.compiler.film

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.model.story.Shows
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import studio.script.model.story.Words

/** What a writer types for the camera walls of an episode: times of the story. The pack holds milliseconds. */
@Serializable
internal data class WallRows(
    val wall: List<WallRow> = emptyList(),
) {
    companion object {
        val TABLE = StoryTable("walls", serializer(), picture = true)
    }
}

/** [at] is the line that hands the wall over. Without one the player has it from an earlier episode. */
@Serializable
@Suppress("LongParameterList") // One block of the binding file, as the writer fills it.
internal data class WallRow(
    @property:Words(false)
    val id: String,
    val starts: StoryInstant,
    val minutes: Int,
    val cameras: List<CameraRow>,
    val at: StoryLine? = null,
    @property:Words(false)
    val plan: String? = null,
)

/** [fast] seconds its clock runs ahead, below zero behind. [known] is the line of the story that says so. */
@Serializable
@Suppress("LongParameterList") // One block of the binding file, as the writer fills it.
internal data class CameraRow(
    @property:Words(false)
    val id: String,
    @property:Words
    val label: String,
    @property:Shows("image") val quiet: AssetId,
    val fast: Int = 0,
    @property:Words(false)
    val known: String? = null,
    @property:Words
    val mark: String? = null,
    val films: List<PieceRow> = emptyList(),
    val dark: List<DarkRow> = emptyList(),
    val exits: List<ExitRow> = emptyList(),
)

@Serializable
internal data class PieceRow(
    @property:Shows("clip") val film: AssetId,
    @Serializable(with = SecondOfDay::class) val at: Int,
)

@Serializable
internal data class DarkRow(
    @Serializable(with = SecondOfDay::class) val from: Int,
    @Serializable(with = SecondOfDay::class) val to: Int,
    @property:Words
    val text: String? = null,
)

@Serializable
internal data class ExitRow(
    @property:Words(false)
    val id: String,
    @property:Words
    val label: String,
    val coords: List<Double>,
    @property:Words(false)
    val to: List<String>,
)

/** Typed as "07 Oct 2031, 17.00". The module of the packed types keeps its own to itself. */
internal object DayAndTime : KSerializer<StoryInstant> {
    override val descriptor = PrimitiveSerialDescriptor("studio.kernel.StoryInstant", PrimitiveKind.LONG)

    override fun deserialize(decoder: Decoder): StoryInstant = StoryInstant(decoder.decodeLong())

    override fun serialize(
        encoder: Encoder,
        value: StoryInstant,
    ) = encoder.encodeLong(value.epochMinute)
}

/** Typed as "17.05" or, since a film is short, "17.05.10". */
internal object SecondOfDay : KSerializer<Int> {
    private val form = Regex("""([01]?\d|2[0-3])[.:]([0-5]\d)(?:[.:]([0-5]\d))?""")

    override val descriptor = PrimitiveSerialDescriptor("studio.film.SecondOfDay", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Int {
        val text = decoder.decodeString()
        val parts = requireNotNull(form.matchEntire(text)) { "'$text' is no time. Write 17.05 or 17.05.10" }.groupValues
        return parts.drop(TIME).fold(MIDNIGHT) { all, part -> all * SIXTY + (part.toIntOrNull() ?: MIDNIGHT) }
    }

    override fun serialize(
        encoder: Encoder,
        value: Int,
    ) = encoder.encodeString(listOf(value / HOUR, value / SIXTY % SIXTY, value % SIXTY).joinToString("."))

    private const val TIME = 1
    private const val MIDNIGHT = 0
    private const val SIXTY = 60
    private const val HOUR = 3_600
}
