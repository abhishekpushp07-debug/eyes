package studio.engine.session

import studio.engine.vm.Input
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

// Host-only values for the decision gate and recording actor behind TitleSession.playFrom.
enum class DirectorMode { IDLE, WAITING_FOCUS }
class DirectorState(
    val mode: DirectorMode = DirectorMode.IDLE,
    val locked: Boolean = false,
    val revealed: Int = 1,
    val gate: Any? = null,
)
class InteractionView(val index: Int, val present: Presentation, val context: OpContext = OpContext.InScene)
class View(val interaction: InteractionView?, val revealed: Int = 1) {
    class Pending(val optional: List<Int> = emptyList())
    class World(val pending: Pending = Pending())
    val raw = World()
}

class StateFlow<T>(var value: T)
class Actor(initial: SessionState) {
    class Call(val expected: SessionState, val input: Input, val completed: (Boolean, String?) -> Unit)
    val state = StateFlow(initial)
    val calls = mutableListOf<Call>()
    fun playFrom(expected: SessionState, input: Input, completed: (Boolean, String?) -> Unit) {
        calls.add(Call(expected, input, completed))
    }
}
