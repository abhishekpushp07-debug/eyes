package studio.engine.session

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.json.JsonObject
import studio.engine.save.AtomicStore
import studio.engine.save.SaveCodec
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SaveFormat
import studio.kernel.TitleId
import studio.script.model.CatalogEntry
import java.io.IOException
import kotlin.coroutines.CoroutineContext

public data class CatalogItem(
    val entry: CatalogEntry,
    val progress: Progress,
)

@Suppress("LongParameterList")
public data class Progress(
    val currentEpisode: Int? = null,
    val fraction: Double = 0.0,
    val finishedEpisodes: Int = 0,
    val lastPlayedMs: Long? = null,
    val playSeconds: Long = 0L,
    val unreadable: Boolean = false,
)

/** The hub never opens an episode. An unreadable slot still has a playable catalog entry. */
public class CatalogLoader(
    private val source: PackSource,
    private val stores: (TitleId) -> AtomicStore,
    private val io: CoroutineContext,
) {
    public suspend fun load(): Outcome<PersistentList<CatalogItem>> =
        withContext(io) {
            source.catalog().map { entries ->
                entries.map { CatalogItem(it, progress(it.id)) }.toPersistentList()
            }
        }

    private fun progress(id: TitleId): Progress =
        try {
            val files = stores(id).files
            val primary = files.read(AtomicStore.MAIN)?.progress(id)
            when {
                primary is Outcome.Ok -> primary.value
                primary?.problemsOrEmpty()?.any { it.code == ProblemCode.SAVE_FORMAT_TOO_NEW } == true -> UNREADABLE
                else -> fallback(id, files, primary == null)
            }
        } catch (_: IOException) {
            UNREADABLE
        }

    private fun fallback(
        id: TitleId,
        files: FileSpace,
        missing: Boolean,
    ): Progress {
        val backup = files.read(AtomicStore.BACKUP)
        if (backup == null && missing) return Progress()
        return backup?.progress(id)?.getOrNull() ?: UNREADABLE
    }

    private fun ByteArray.progress(id: TitleId): Outcome<Progress> =
        SaveCodec.checked(this) { version, text ->
            val header = projection.decodeFromString(Header.serializer(), text)
            require(header.formatVersion == version && header.titleId == id.value)
            require(header.current == null || header.current.key.title == id)
            header.progress()
        }
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Suppress("LongParameterList")
private data class Header(
    @JsonNames("title") val titleId: String,
    val season: Finished = Finished(),
    val current: Position? = null,
    val updatedMs: Long,
    val playSeconds: Long,
    val formatVersion: Int = SaveFormat.CURRENT,
) {
    fun progress(): Progress =
        Progress(
            current?.key?.episode,
            current?.fraction() ?: ZERO,
            season.results.size,
            updatedMs,
            playSeconds,
        )
}

/** Old slots have a different inventory layout. The shelf needs only the number of endings. */
@Serializable
private data class Finished(
    val results: List<JsonObject> = emptyList(),
)

@Serializable
private data class Position(
    val key: EpisodeKey,
    val opIndex: Int,
    val totalOps: Int,
) {
    fun fraction(): Double = if (totalOps > NONE) (opIndex.toDouble() / totalOps).coerceIn(ZERO, COMPLETE) else ZERO
}

private val projection = Json { ignoreUnknownKeys = true }
private val UNREADABLE = Progress(unreadable = true)
private const val NONE = 0
private const val ZERO = 0.0
private const val COMPLETE = 1.0
