package studio.script.compiler.resolve

import studio.kernel.AppId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item

// Synthetic season data only. All anchor selection runs in the compiler.
class SeasonEpisode(val ast: Script?)
class Script(val items: List<Item>)
sealed interface Context {
    data class InThread(val id: ThreadId) : Context
}

class SeasonTree(val contexts: Map<SourceRef, Context>, private val inferred: String?) {
    val resolved = this
    val vocab = this
    fun toolFor(prompt: String) = inferred.takeIf { prompt.isNotBlank() }
    val pins = PinTable()
    class PinTable {
        val pins = mapOf(PinId("tag") to Unit)
    }
    val apps = emptySet<AppId>()
    val threads = ThreadTable()

    class ThreadTable {
        val threads = emptyMap<ThreadId, Unit>()
    }
}
