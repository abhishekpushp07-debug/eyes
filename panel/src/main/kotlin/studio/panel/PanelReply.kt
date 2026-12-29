package studio.panel

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** What became of the place, so that nobody reads "we changed it" over something that stays as it is. */
@Serializable
public enum class ReplyAbout(
    /** Meant for those under whom something broke, and not for those whom the story lost. */
    internal val broke: Boolean = false,
) {
    @SerialName("changed")
    CHANGED,

    @SerialName("kept")
    KEPT,

    @SerialName("asked")
    ASKED,

    @SerialName("mended")
    MENDED(broke = true),

    @SerialName("not mended")
    NOT_MENDED(broke = true),
}

/**
 * What is said to everybody who was lost between line [at] and line [until] of an earlier build, or under whom something
 * broke there. The next build
 * carries all replies, sealed like the story, and who gets to see which one is decided on the phone: nobody has to be told
 * who was lost, and the build names no one.
 */
@Serializable
public data class PanelReply(
    val at: PanelLine,
    val until: Int = at.line,
    /** What the story's clock said there, `21:14`. */
    val clock: String,
    val text: String,
    val about: ReplyAbout = ReplyAbout.CHANGED,
) {
    internal fun answers(record: PanelRecord): Boolean {
        val meant = if (about.broke) record is PanelRecord.Broken else record is PanelRecord.Lost
        return meant && record.at.copy(line = at.line) == at && record.at.line in at.line..until
    }

    public companion object {
        /** Where the replies lie in the folder of a sealed title. */
        public const val FILE: String = "panel.json"
        private val rows = ListSerializer(serializer())

        public fun write(replies: List<PanelReply>): String = Json.encodeToString(rows, replies)

        /** A file that is not understood holds no reply. It never keeps anybody from playing. */
        public fun read(text: String): List<PanelReply> =
            try {
                Json.decodeFromString(rows, text)
            } catch (_: IllegalArgumentException) {
                emptyList()
            }
    }
}
