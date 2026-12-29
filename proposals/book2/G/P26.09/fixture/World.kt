package studio.engine.world

import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

// Links for unused Emit payloads.
typealias Ctx = OpContext
class EngineFault(val code: studio.kernel.ProblemCode, val message: String)
class EpisodeKey
class EpisodeResult

// Only types touched by the input constructors and journal reference selection.
data class PlayerPin(val evidenceId: PinId, val thread: ThreadId, val seq: Int, val episode: Int)
enum class Status { RUNNING }
class World(
    val pending: Pending = Pending(),
    val clock: studio.kernel.StoryInstant? = null,
    val question: studio.engine.session.InteractionView? = null,
    val seq: Int = 1,
) {
    val fault: EngineFault? = null
    val result: EpisodeResult? = null
    val context = OpContext.InScene
    val pages = emptySet<Int>()
    val status = Status.RUNNING
}
class Pending(val attempts: Map<Int, Attempt> = emptyMap(), val optional: Set<Int> = emptySet(), val page: Int? = null) {
    fun attempt(index: Int) = attempts[index] ?: Attempt(emptyList())
}
class Attempt(val tried: List<Int>)
