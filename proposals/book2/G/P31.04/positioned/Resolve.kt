package studio.script.compiler.resolve

import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item

sealed interface Context {
    class InThread(val id: ThreadId) : Context
}
class ThreadId(val value: String)
class Resolved(val contexts: Map<SourceRef, Context> = emptyMap())
class Ast(val items: List<Item>)
class SeasonEpisode(val number: Int, val ast: Ast?, val branches: List<BranchBlock> = emptyList()) {
    val media = emptyMap<SourceRef, MediaMessage>()
}
class Origin(val episode: Int, val pin: Item.Pin)
class PinIndex(val pins: Map<PinId, Origin> = emptyMap())
class SeasonTree(val episodes: List<SeasonEpisode>, val pins: PinIndex = PinIndex(), val resolved: Resolved = Resolved())
class FlagRegistry(val flags: Map<studio.kernel.FlagId, List<FlagOrigin>> = emptyMap())
class FlagOrigin(val episode: Int, val ref: SourceRef)
