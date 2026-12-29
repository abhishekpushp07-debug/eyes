package studio.engine.session

import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.AppDef
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation

// Only the dependencies of the pinned decision gate and writer forwarding method.
class Pack(val interactions: List<InteractionDef>)
class InteractionView(val index: Int, val present: Presentation, val context: Ctx)
class View(
    val raw: World,
    val revealed: Int,
    val pack: Pack?,
    val interaction: InteractionView?,
    private val visible: Map<Ctx, List<Item>>,
) {
    fun items(context: Ctx): List<Item> = visible[context].orEmpty()
}

class Title(val manifest: Manifest)
class Manifest(val apps: List<AppDef>)
class StateFlow<T>(var value: T)
class Actor(initial: SessionState) {
    class Request(val source: SessionState, val input: Input, val completed: (Boolean, String?) -> Unit)

    val state = StateFlow(initial)
    val requests = mutableListOf<Request>()
    fun playFrom(expected: SessionState, input: Input, completed: (Boolean, String?) -> Unit) {
        requests.add(Request(expected, input, completed))
    }
}
