package studio.script.model.ir

import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId

sealed interface OpContext {
    data class InThread(val id: ThreadId) : OpContext
    data class InApp(val id: AppId) : OpContext
}
sealed interface Body {
    class Text(val text: String) : Body
    class Doc(val name: String) : Body
    class Media(val caption: String, val transcript: String?) : Body
    class Forward(val what: String) : Body
}
sealed interface FileContent {
    class OldChat(val id: ThreadId) : FileContent
    class Document : FileContent
}
data class FileDef(val id: AssetId, val source: FileContent)
class FileDirectory(val files: List<FileDef>)
sealed interface Target {
    data class Pin(val id: PinId) : Target
    data class Line(val file: AssetId, val number: Int) : Target
}
data class InfoTarget(val thread: ThreadId, val row: String) : Target
class InfoPage(val thread: ThreadId)
class VisibleInfo(val page: InfoPage, val rows: Set<String>) {
    fun target(row: String) = if (row in rows) InfoTarget(page.thread, row) else null
}
class EpisodePack(
    val lines: Map<AssetId, List<String>>,
    val info: VisibleInfo,
    val checkWorker: () -> Unit,
)
