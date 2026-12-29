package studio.engine.director

import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.ThreadId

enum class DirectorMode { PLAYING, PAUSED }
class Director(val locked: Boolean = false, val gate: Any? = null, val mode: DirectorMode = DirectorMode.PLAYING)
class RevealedWorld(
    val rows: Map<ThreadId, List<Item>> = emptyMap(),
    val revealed: Int = 0,
) {
    fun items(context: Ctx) = rows[context.id].orEmpty()
}
