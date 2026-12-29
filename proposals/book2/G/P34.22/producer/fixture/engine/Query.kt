package studio.engine.query

import studio.engine.director.RevealedWorld
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.*
import studio.script.model.ir.Target

class InteractionView
fun RevealedWorld.incomingMessages() = rows
class ArgumentFile(val passages: List<Pair<Target, String>>)
fun EpisodePack.filePage(file: FileDef): ArgumentFile {
    checkWorker()
    return ArgumentFile(lines[file.id].orEmpty().mapIndexed { i, text -> Target.Line(file.id, i + 1) to text })
}
fun World.infoAt(pack: EpisodePack, thread: ThreadId, through: Int): VisibleInfo? {
    pack.checkWorker()
    return pack.info.takeIf { it.page.thread == thread && through >= 2 }
}
fun sameGroupInfo(first: VisibleInfo?, second: VisibleInfo?) =
    first?.page === second?.page && first?.rows == second?.rows
