package studio.apps.files.list

import androidx.compose.runtime.Stable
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
