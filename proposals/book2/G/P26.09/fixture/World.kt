package studio.engine.world

import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

// Links for unused Emit payloads.
typealias Ctx = OpContext
class EngineFault
class EpisodeKey
class EpisodeResult

// Only types touched by the input constructors and journal reference selection.
data class PlayerPin(val evidenceId: PinId, val thread: ThreadId, val seq: Int, val episode: Int)
class World(val pending: Pending = Pending())
class Pending(val attempts: Map<Int, Attempt> = emptyMap(), val optional: Set<Int> = emptySet()) {
    fun attempt(index: Int) = attempts[index] ?: Attempt(emptyList())
}
class Attempt(val tried: List<Int>)
