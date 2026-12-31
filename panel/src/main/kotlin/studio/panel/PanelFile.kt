package studio.panel

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import studio.script.model.seal.BuildMark

/** The player's own words to the writer. They lie apart from the records and are handed over only when he ticks them. */
@Serializable
@SerialName("words")
public data class PanelWords(
    val at: PanelLine,
    val day: PanelDay,
    val text: String,
    val ticked: Boolean = false,
)

/** What can be said of a file and not of the player. */
public data class PanelPaper(
    /** Without it nobody knows how old the file is, and whoever played on since then is not to be called lost. */
    val handed: PanelDay? = null,
    /** Lines that a later version wrote, or that were damaged. They were left out, and nothing else was. */
    val skipped: Int = 0,
    /** An older page of his that nobody can read any more lies beside this one. It is his and is never handed over. */
    val aside: Boolean = false,
)

/**
 * Everything the panel knows about one player: one line of JSON for each thing, which he can open and read himself.
 * The first line carries the mark of his build. The file only grows, and every line brings its own line break in front,
 * so a phone that dies in the middle of writing loses one line and never the next one.
 */
public data class PanelFile(
    val mark: BuildMark,
    val yes: PanelYes = PanelYes(),
    val records: List<PanelRecord> = emptyList(),
    val words: List<PanelWords> = emptyList(),
    val paper: PanelPaper = PanelPaper(),
) {
    public val skipped: Int get() = paper.skipped

    /** What to append for this record, and nothing at all while the player has not said yes to it. */
    public fun lineFor(record: PanelRecord): String? =
        if (yes.counts == null) null else "\n" + json.encodeToString(PanelRecord.serializer(), record)

    /** The whole file, and with the day on which it is [handed] over. Words he has not ticked are not in it. */
    public fun text(handed: PanelDay? = null): String =
        buildString {
            append(line(Head.serializer(), Head(mark = mark.value, handed = handed)).trimStart())
            append(lineFor(yes))
            for (record in records) append(lineFor(record).orEmpty())
            for (own in words) if (own.ticked) append(lineFor(own))
        }

    private fun with(row: JsonObject): PanelFile? =
        when ((row[KIND] as? JsonPrimitive)?.content) {
            YES -> row.read(PanelYes.serializer())?.let { copy(yes = it) }
            WORDS -> row.read(PanelWords.serializer())?.let { copy(words = words + it) }
            else -> row.read(PanelRecord.serializer())?.let { copy(records = records + it) }
        }

    @Serializable
    @SerialName("panel")
    private class Head(
        val format: Int = FORMAT,
        val mark: String,
        val handed: PanelDay? = null,
    )

    public companion object {
        private const val FORMAT = 1
        private const val HEAD_LINES = 1
        private const val KIND = "kind"
        private const val YES = "yes"
        private const val WORDS = "words"
        private val json =
            Json {
                classDiscriminator = KIND
                ignoreUnknownKeys = true
                encodeDefaults = true
                explicitNulls = false
            }

        /** What to append when a yes is given or taken back. The last one in the file is the one that holds. */
        public fun lineFor(yes: PanelYes): String = line(PanelYes.serializer(), yes)

        public fun lineFor(words: PanelWords): String = line(PanelWords.serializer(), words)

        /**
         * Reads what is there. A last line that was cut off while it was written is dropped without a word; any other
         * line that is not understood is counted. Gives nothing when the text is no panel file.
         */
        public fun read(text: String): PanelFile? {
            val rows = text.lines().filter(String::isNotBlank).map(::parse)
            val head = rows.firstOrNull()?.takeIf { it.isA("panel") }?.read(Head.serializer())
            val mark = BuildMark.of(head?.mark.orEmpty()) ?: return null
            val empty = PanelFile(mark, paper = PanelPaper(head?.handed))
            val whole = if (rows.last() == null) rows.dropLast(HEAD_LINES) else rows
            return whole.drop(HEAD_LINES).fold(empty) { file, row ->
                row?.let(file::with) ?: file.copy(paper = file.paper.copy(skipped = file.skipped.inc()))
            }
        }

        /** The words of one player, from the file of their own on his phone. */
        public fun readWords(text: String): List<PanelWords> =
            text.lines().mapNotNull { row -> parse(row)?.takeIf { it.isA(WORDS) }?.read(PanelWords.serializer()) }

        private fun JsonObject.isA(kind: String) = (this[KIND] as? JsonPrimitive)?.content == kind

        private fun <T> line(
            serializer: KSerializer<T>,
            value: T,
        ): String {
            val kind = KIND to JsonPrimitive(serializer.descriptor.serialName)
            return "\n" + JsonObject(mapOf(kind) + json.encodeToJsonElement(serializer, value).jsonObject)
        }

        private fun parse(row: String): JsonObject? =
            try {
                json.parseToJsonElement(row) as? JsonObject
            } catch (_: IllegalArgumentException) {
                null
            }

        private fun <T> JsonObject.read(serializer: KSerializer<T>): T? =
            try {
                json.decodeFromJsonElement(serializer, this)
            } catch (_: IllegalArgumentException) {
                null
            }
    }
}
