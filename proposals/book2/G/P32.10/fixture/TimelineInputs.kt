package studio.script.model.ir

class EpisodePack(val ops: List<Op>)
class PageDef
enum class Presentation { ACTION, PROOF }
enum class Resolution { OPTIONAL, COMMIT }
class InteractionDef(
    val present: Presentation,
    val tool: Unit,
    val resolve: Resolution,
    val prompt: Unit,
    val anchor: Unit,
    val options: Unit,
    val closesAt: Int,
)
