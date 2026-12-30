package studio.script.compiler.resolve

import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item

sealed interface Context {
    data class InThread(val id: ThreadId) : Context
}
class SeasonTree(val resolved: Resolved)
class Resolved(val contexts: Map<SourceRef, Context>)
class SeasonEpisode(val ast: Ast?)
class Ast(val items: List<Item>)
