package studio.script.compiler.resolve

import studio.kernel.AppId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item

sealed interface Context {
    data object InScene : Context
    data class InApp(val id: AppId) : Context
    data class InThread(val id: ThreadId) : Context
}
class SeasonTree(val resolved: Resolved, val apps: List<AppId> = emptyList())
class Resolved(val contexts: Map<SourceRef, Context>, val threads: Threads = Threads())
class Threads(val threads: Map<ThreadId, Unit> = emptyMap())
class SeasonEpisode(val ast: Ast?)
class Ast(val items: List<Item>)
