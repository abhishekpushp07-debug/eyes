package studio.engine.session

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.engine.director.Cue
import studio.engine.director.CueBus
import studio.engine.director.DirectorMode
import studio.engine.director.RevealLoop
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Status
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity

/**
 * Actor-owned boundary between a speculative VM step and the public session.
 * A healthy save-backed session may only display an input once its prefix is on disk.
 * A failed disk enters explicit memory-only play until the entire prefix catches up.
 * The writer still conflates snapshots, and the actor never waits for IO on a normal tap.
 */
internal class SessionPublication(
    initial: SessionState,
    private val persistent: Boolean,
) {
    private val visible = MutableStateFlow(initial)
    private val bus = CueBus()
    private val pending = ArrayDeque<Signal>()
    private var inputs = INITIAL
    private var replacing = false
    val state: StateFlow<SessionState> = visible.asStateFlow()
    val cues: Flow<Cue> = bus.events
    var current: SessionState = initial
        private set

    private val held: Boolean
        get() = persistent && (replacing || (current.saveHealth == SaveHealth.OK && inputs > current.committedInputs))

    /** A new empty journal can also replace a nonempty durable one. Counts alone cannot mark that boundary. */
    fun beginRun(replacement: Boolean) {
        pending.clear()
        replacing = replacement
    }

    fun offer(
        next: SessionState,
        count: Int = inputs,
    ) {
        inputs = count
        current = next
        if (!held) show(next, inputs)
    }

    /** The completed write may precede a newer accepted step. Publish only its own immutable frame. */
    fun acknowledge(
        snapshot: SessionState,
        count: Int,
        health: SaveHealth,
    ) {
        if (count < current.committedInputs) return
        replacing = false
        if (health == SaveHealth.OK && count < inputs) {
            if (current.saveHealth is SaveHealth.FAILING) {
                // Avoid rewinding memory-only play or clearing its warning while input is still missing.
                offer(current.copy(committedInputs = count))
            } else if (count > current.committedInputs) {
                current = current.acknowledge(count, health)
                show(snapshot.acknowledge(count, health), count)
            }
        } else {
            offer(current.acknowledge(count, health))
        }
    }

    fun reject(reason: String) {
        val problem = Problem(ProblemCode.ENGINE_INPUT_INVALID, Severity.ERROR, reason)
        offer(current.copy(lastRejection = problem))
    }

    /** Keep the last good world and its journal intact. Failed input never becomes a durable step. */
    fun accepted(
        result: Outcome<Step>,
        input: Input,
        loop: RevealLoop,
    ): Step? {
        if (result is Outcome.Err) {
            offer(current.copy(lastRejection = result.problems.first()))
            return null
        }
        val step = checkNotNull(result.getOrNull())
        val fault = step.world.fault ?: return step
        if (input == Input.Send) step.lastGood?.let(loop::restoreSend)
        val issue = Problem(fault.code, Severity.ERROR, fault.message)
        offer(current.copy(status = SessionStatus.FAULTED, lastRejection = issue))
        return null
    }

    fun retryStep() {
        if (current.status == SessionStatus.FAULTED && current.view.raw.status == Status.RUNNING) {
            offer(current.copy(status = SessionStatus.PLAYING, lastRejection = null))
        }
    }

    fun cue(
        cue: Cue,
        paused: Boolean,
    ) {
        if (paused) return
        if (held) {
            if (pending.size == CAPACITY) pending.removeFirst()
            pending.addLast(Signal(inputs, cue))
        } else {
            bus.publish(cue, false)
        }
    }

    fun close() {
        pending.clear()
        visible.value = visible.value.copy(status = SessionStatus.CLOSED)
    }

    private fun show(
        frame: SessionState,
        through: Int,
    ) {
        visible.value = frame
        val paused = current.director.mode == DirectorMode.PAUSED
        while (pending.isNotEmpty() && pending.first().inputs <= through) {
            bus.publish(pending.removeFirst().cue, paused)
        }
    }

    private class Signal(
        val inputs: Int,
        val cue: Cue,
    )

    private companion object {
        const val CAPACITY = 32
    }
}
