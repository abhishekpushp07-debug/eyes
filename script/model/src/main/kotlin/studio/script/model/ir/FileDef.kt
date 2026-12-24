@file:UseSerializers(
    AssetIdSerializer::class,
    DateSerializer::class,
    PinSerializer::class,
    SeasonIdSerializer::class,
    ThreadIdSerializer::class,
)

package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.AssetIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.SeasonIdSerializer
import studio.script.model.ThreadIdSerializer
import studio.script.model.frozenList

@Serializable
public data class FileOrigin(
    val season: SeasonId,
    val episode: Int,
)

/** Documents and logs point to their existing episode direction records. */
@Serializable
public sealed interface FileContent {
    @Serializable
    @SerialName("document")
    public data class Document(
        val id: String,
        val origin: FileOrigin,
        val lineCount: Int,
    ) : FileContent

    @Serializable
    @SerialName("old-chat")
    public data class OldChat(
        val id: ThreadId,
    ) : FileContent

    @Serializable
    @SerialName("image")
    public data class Image(
        val id: AssetId,
    ) : FileContent

    @Serializable
    @SerialName("log")
    public data class Log(
        val id: String,
        val origin: FileOrigin,
    ) : FileContent {
        /** An invalid register cannot drop a row and silently renumber subsequent evidence. */
        public class Table private constructor(
            public val columns: List<String>,
            public val rows: List<Row>,
        ) {
            public companion object {
                public fun read(record: JsonObject?): Table? {
                    if (record == null) return null
                    val entries = record["rows"] as? JsonArray ?: return null
                    val columns = record.labels("columns") ?: return null
                    val rows =
                        buildList(entries.size) {
                            for (entry in entries) add((entry as? JsonObject)?.row(columns.size) ?: return null)
                        }
                    return Table(columns, rows)
                }

                private fun JsonObject.row(width: Int): Row? {
                    val time = value("time")?.let { StoryClock.parse(it).getOrNull() } ?: return null
                    val text = value("text") ?: return null
                    val cells = labels("cells")?.takeIf { it.size == width } ?: return null
                    return Row(time, text, cells)
                }

                private fun JsonObject.value(key: String): String? =
                    (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

                private fun JsonObject.labels(key: String): List<String>? {
                    val values = get(key) ?: return emptyList()
                    if (values !is JsonArray) return null
                    return buildList(values.size) {
                        for (value in values) {
                            if (value !is JsonPrimitive || !value.isString || value.content.isBlank()) return null
                            add(value.content)
                        }
                    }
                }
            }
        }

        public class Row internal constructor(
            public val time: StoryClock,
            public val text: String,
            public val cells: List<String>,
        ) {
            public val label: String get() = if (cells.isEmpty()) text else cells.joinToString(" · ", "$text · ")
        }
    }
}

@Serializable
public sealed interface FileVisibility {
    @Serializable
    @SerialName("always")
    public data object Always : FileVisibility

    @Serializable
    @SerialName("pin")
    public data class Granted(
        val pin: PinId,
        val season: SeasonId,
    ) : FileVisibility

    /** Unlock on reveal of this operation. No anchor text or source path is shipped. */
    @Serializable
    @SerialName("anchor")
    public data class AtAnchor(
        val origin: FileOrigin,
        val pc: Int,
    ) : FileVisibility
}

@Serializable
public data class FileFolder(
    val id: String,
    val name: String,
)

@Serializable
public data class FileDetails(
    val folder: String,
    val name: String,
    val date: StoryDate,
)

@Serializable
public data class FileDef(
    val id: AssetId,
    val details: FileDetails,
    val source: FileContent,
    val visibleFrom: FileVisibility,
)

@Serializable
@ConsistentCopyVisibility
public data class FileDirectory private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val folders: List<FileFolder>,
    @Serializable(with = FrozenListSerializer::class)
    val files: List<FileDef>,
) {
    public constructor(
        folders: Collection<FileFolder>,
        files: Collection<FileDef>,
    ) : this(folders.frozenList(), files.frozenList())
}
