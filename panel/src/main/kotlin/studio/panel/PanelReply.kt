package studio.panel

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** What became of the place, so that nobody reads "we changed it" over something that stays as it is. */
@Serializable
public enum class ReplyAbout {
    @SerialName("changed")
    CHANGED,

    @SerialName("kept")
    KEPT,

    @SerialName("asked")
    ASKED,
}

/**
 * What is said to everybody who was lost between line [at] and line [until] of an earlier build, or under whom something
 * [broke] there, or who [wrote] there. The next build carries all replies, sealed like the story, and who gets to see
 * which one is decided on the phone: nobody has to be told who was lost, and the build names no one.
 */
@Suppress("LongParameterList") // One card: the place, what it says, and to whom.
@Serializable
public data class PanelReply(
    val at: PanelLine,
    val until: Int = at.line,
    /** What the story's clock said there, `21:14`. */
    val clock: String,
    val text: String,
    val about: ReplyAbout = ReplyAbout.CHANGED,
    /** Then it is for those under whom just this broke, and for nobody whom the story lost. */
    val broke: BrokenHow? = null,
    /** Then it is for those who gave the writer a sentence of that day, and for nobody who was only lost there. */
    val wrote: PanelDay? = null,
) {
    internal fun answers(record: PanelRecord): Boolean {
        val meant =
            if (broke ==
                null
            ) {
                record is PanelRecord.Lost
            } else {
                record is PanelRecord.Broken && record.how == broke
            }
        return meant && wrote == null && isAt(record.at)
    }

    /** What he did not tick nobody has read, so nobody answers it. */
    internal fun answers(words: PanelWords): Boolean = words.ticked && words.day == wrote && isAt(words.at)

    private fun isAt(place: PanelLine) = place.copy(line = at.line) == at && place.line in at.line..until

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
