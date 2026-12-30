package studio.apps.files.list

import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import studio.apps.files.doc.DocumentLocation
import studio.engine.search.FileSearch
import studio.kernel.AssetId
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import kotlin.coroutines.CoroutineContext

internal typealias FileGroups = Map<String, List<FileHit>>

/** Line addresses are one-based within the exact revealed document, register or archived thread. */
internal class FileHit(
    val file: FileDef,
    val line: Int? = null,
    private val query: String = "",
) {
    fun documentLocation(): DocumentLocation? = line?.let { DocumentLocation(it, query) }
}

/** Which file lies open, and at which line, by name. A file that is no longer here or not open to him leaves the list. */
internal fun FileDirectory.hits(): Saver<FileHit?, Any> =
    listSaver(
        save = { hit -> listOf(hit?.file?.id?.value, hit?.line) },
        restore = { (id, line) -> files.find { it.id.value == id }?.let { FileHit(it, line as? Int) } },
    )

/** Only the displayed directory can supply content. Replacing it also replaces the lazy index. */
@Stable
internal class FileQueries(
    private val background: CoroutineContext,
    private val lines: (FileDef) -> List<String>,
) {
    fun forDirectory(directory: FileDirectory): suspend (String) -> FileGroups {
        val listing by lazy { FilesList.project(directory.files, FileDef::id) { true } }
        val index by lazy { FileSearch(directory, lines) }
        return { query ->
            withContext(background) {
                ensureActive()
                var positions = emptyMap<AssetId, Int>()
                val files =
                    listing.search(query) { text, _ ->
                        val search = index
                        ensureActive()
                        positions = search.firstLines(text)
                        positions.keys
                    }
                ensureActive()
                files
                    .map { file ->
                        val row = positions[file.id]?.takeIf { it > NAME_ONLY }
                        FileHit(file, row, query)
                    }.groupBy { it.file.details.folder }
            }
        }
    }
}

private const val NAME_ONLY = 0
