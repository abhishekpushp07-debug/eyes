@file:UseSerializers(InstantSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.EncodeDefault.Mode.NEVER
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.InstantSerializer
import studio.script.model.ir.PictureDetails

/**
 * What a picture file says about itself. A fact the file does not carry stays null, and the sheet says
 * "not recorded" instead of leaving the line out: a forwarded copy has lost them, and that is a clue too.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class PictureFacts(
    /** The moment the shutter closed. Never the moment the picture was sent. */
    @EncodeDefault(NEVER) val made: StoryInstant? = null,
    @EncodeDefault(NEVER) val sent: StoryInstant? = null,
    @EncodeDefault(NEVER) val device: String? = null,
    @EncodeDefault(NEVER) val place: String? = null,
    /** False is a statement ("untouched"); null means that the file does not say. */
    @EncodeDefault(NEVER) val edited: Boolean? = null,
) {
    /** One line of the details sheet. A detail in the story names it by its serial name. */
    @Serializable
    public enum class Field {
        @SerialName("made")
        MADE,

        @SerialName("sent")
        SENT,

        @SerialName("device")
        DEVICE,

        @SerialName("place")
        PLACE,

        @SerialName("edited")
        EDITED,

        ;

        public val wire: String get() = name.lowercase()

        public companion object {
            public fun of(wire: String): Field? = entries.firstOrNull { it.wire == wire }
        }
    }

    /** A line without a record cannot be taken as evidence of anything. */
    public fun records(field: Field): Boolean =
        when (field) {
            Field.MADE -> made != null
            Field.SENT -> sent != null
            Field.DEVICE -> device != null
            Field.PLACE -> place != null
            Field.EDITED -> edited != null
        }

    public fun valid(): Boolean = Field.entries.any(::records) && listOfNotNull(device, place).all { it.isLine() }

    private fun String.isLine(): Boolean = isNotBlank() && none(Char::isISOControl)

    public companion object {
        /** Older picture details carry clock times only; the revealed message gives the day. A later clock is the eve. */
        public fun of(
            details: PictureDetails,
            day: StoryDate,
        ): PictureFacts {
            val sent = details.sent?.let { StoryInstant(day, it) }
            val made = details.taken?.let { StoryInstant(day, it) }
            val eve = made != null && sent != null && made > sent
            return PictureFacts(if (eve) made + -DAY else made, sent, details.device)
        }

        private const val DAY = 1_440L
    }
}
