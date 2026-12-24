package studio.apps.files.list

import androidx.compose.runtime.Stable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import studio.engine.search.FileSearch
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import kotlin.coroutines.CoroutineContext

internal typealias FileGroups = Map<String, List<FileDef>>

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
                val files =
                    listing.search(query) { text, _ ->
                        val search = index
                        ensureActive()
                        search.find(text)
                    }
                ensureActive()
                files.groupBy { it.details.folder }
            }
        }
    }
}
