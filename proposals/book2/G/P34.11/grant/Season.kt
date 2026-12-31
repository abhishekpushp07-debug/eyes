package studio.script.compiler.resolve

import studio.kernel.*
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item

class FlagRegistry(val flags: Map<FlagId, List<Origin>> = emptyMap())
class Origin(val episode: Int, val ref: SourceRef)
class SeasonEpisode(val number: Int, val ast: EpisodeAst?, val branches: List<BranchBlock>,
    val media: Map<SourceRef, MediaMessage> = emptyMap(),
)
class SeasonTree(
    val episodes: List<SeasonEpisode>,
    val pins: Registry = Registry(),
    val resolved: Resolved = Resolved(),
)
class Registry(val pins: Map<PinId, Declared> = emptyMap())
class Declared(val episode: Int, val pin: Item.Pin)
class Resolved(val contexts: Map<SourceRef, Context> = emptyMap())
sealed interface Context {
    class InThread(val id: ThreadId) : Context
}
