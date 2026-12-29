package studio.script.model.ir

import studio.kernel.ThreadId

sealed class OpContext(val id: ThreadId) {
    data class InThread(val thread: ThreadId) : OpContext(thread)
}
sealed interface Body {
    class Text(val text: String) : Body
    class Doc(val name: String) : Body
    class Media(val caption: String, val transcript: String?) : Body
    class Forward(val what: String) : Body
}
sealed interface FileContent {
    class OldChat(val id: ThreadId) : FileContent
}
data class FileDef(val id: Int, val source: FileContent)
class FileDirectory(val files: List<FileDef>)
