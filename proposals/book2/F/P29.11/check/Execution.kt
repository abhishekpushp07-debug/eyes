@file:Suppress("UNUSED_PARAMETER")

package studio.engine.vm

import studio.engine.world.Pending
import studio.engine.world.World
import studio.script.model.ir.EpisodePack

// Synthetic boundaries for a single blocking choice. No JSON parsing, op execution or outcome effects.
internal data class JsonPrimitive(val intOrNull: Int?)
internal fun EpisodePack.choiceDirection(index: Int): Map<String, Any>? = buildMap {
    if (deadline != null) put("deadline", JsonPrimitive(deadline))
    if (option != null) put("onTimeout", JsonPrimitive(option))
}
internal enum class CloseReason { TIMED_OUT }
public typealias Emit = Int
internal fun World.endingBookmark(input: Input) = false

internal class Execution(val pack: EpisodePack, var world: World) {
    var block: Block? = null
    val emits = emptyList<Emit>()
    val visited = emptyList<Int>()
    fun drive() { block = if (pack.fault) Block.Faulted else Block.Ended }
    fun contentFault() { block = Block.Faulted }
    fun close(index: Int, reason: CloseReason) {
        world = world.copy(pending = Pending(), skipped = world.skipped + 1)
    }
    fun pick(input: Input.Choose): String? {
        if (open(input.interaction)?.options?.getOrNull(input.option) == null) return "Invalid option"
        answer(input.interaction, input.option, false)
        return null
    }
    fun answer(index: Int, option: Int, retry: Boolean) {
        world = world.copy(pending = Pending(), picks = world.picks + option)
    }
    fun advance() = Unit
    fun recordInput(input: Input, result: Int? = null) = Unit
    fun attempt(index: Int, option: Int) = Unit
    fun offerActionPin(index: Int): Unit = error("Not an action fixture")
}
