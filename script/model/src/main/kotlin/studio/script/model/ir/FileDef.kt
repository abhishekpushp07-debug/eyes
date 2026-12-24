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
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.SeasonId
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
    ) : FileContent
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
