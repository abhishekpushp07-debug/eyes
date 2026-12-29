package studio.engine.director

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.World

// Unused DirectorState payloads.
class Notice
class Composing(val context: Ctx)
class ReadyToSend(val context: Ctx)
class DraftGhost
class EpisodeEnding
class SceneStarts
class Tension
class Ambient
class Nudge
class Cue
class CueBus {
    val events = MutableSharedFlow<Cue>()
    fun publish(cue: Cue, paused: Boolean) = Unit
}

internal class DirectorSnapshot(val completedEmits: Int, val elapsedHoldMs: Long = 0L) {
    fun displayedLockIndex(emits: List<Emit>): Int? = error("no saved run")
}
internal class ProofReply(val seq: Int)
internal fun Step.proofReply(pack: Unit): ProofReply? = null
internal const val ZERO_MS = 0L
internal class Holds { fun before(pack: Unit, index: Int) = Unit }

// Drive the pinned schedule to a synthetic wait, with no background timers.
internal class Playback(val output: MutableStateFlow<DirectorState>) {
    val current get() = output.value
    val pack = Unit
    val holds = Holds()
    val progress = Progress(null)
    val queue = ArrayDeque<Playback.() -> Unit>()
    fun capture() = DirectorSnapshot(progress.completed)
    fun dismissedDraft(): Int? = null
    fun restoreLabels(step: Step, lock: Emit.Locked?): Unit = error("no saved run")
    fun rehydrate(world: World): Unit = error("no saved run")
    fun enqueueLock(event: Emit.Locked, displayed: Boolean): Unit = error("no lock")
    fun enqueueItem(event: Emit.ItemAdded, reply: ProofReply?) {
        queue.add { output.value = current.copy(revealed = event.item.seq) }
    }
    fun enqueueSilence(context: Ctx, minutes: Int) {
        queue.add { output.value = current.copy(mode = DirectorMode.HOLDING) }
    }
    fun finish() {
        output.value = current.copy(mode = DirectorMode.IDLE)
        while (queue.isNotEmpty() && current.mode != DirectorMode.HOLDING) queue.removeFirst()()
    }
}
