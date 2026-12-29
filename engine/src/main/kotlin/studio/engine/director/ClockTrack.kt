package studio.engine.director

import studio.engine.vm.Block
import studio.engine.vm.Step
import studio.engine.vm.deadlineSeconds

private const val SECOND_MS = 1_000L

/** The open question. Its [clock] stands until the player has [seen] it, and calls out once. */
private data class Fuse(
    val interaction: Int,
    val clock: Countdown,
    val seen: Boolean = false,
    val called: Boolean = false,
)

/** The only place where a player's time is spent. It never asks a clock itself: the reveal loop says what has passed. */
internal class ClockTrack {
    var policy: TimePolicy = TimePolicy.Standard
    private var fuse: Fuse? = null
    private var running = false

    /** The question on the screen goes on running while the story waits for the player to come back to it. */
    val seen: Boolean get() = fuse?.seen == true

    val nextDelayMs: Long
        get() {
            val clock = fuse?.clock
            if (clock == null || !running || clock.spent || policy == TimePolicy.Untimed) return Long.MAX_VALUE
            return clock.remaining(policy)
        }

    /** The same question asked again after a hint keeps its clock. */
    fun ask(
        interaction: Int,
        ms: Long,
    ) {
        if (fuse?.interaction != interaction) fuse = Fuse(interaction, Countdown(ms))
    }

    /** A clock ends with its question. */
    fun keep(interaction: Int?) {
        if (fuse?.interaction != interaction) fuse = null
    }

    fun run(answerable: Boolean) {
        running = answerable
        if (answerable) fuse = fuse?.copy(seen = true)
    }

    fun elapse(ms: Long) {
        if (running) fuse = fuse?.let { it.copy(clock = it.clock.spend(ms, policy)) }
    }

    /** The question whose time is over once [ms] more have passed. */
    fun spentAt(ms: Long): Int? {
        val open = fuse ?: return null
        val clock = if (running) open.clock.spend(ms, policy) else open.clock
        return open.interaction.takeIf { clock.spent }
    }

    /** Hands over a spent question once. */
    fun expired(): Int? {
        val open = fuse?.takeIf { it.clock.spent && !it.called } ?: return null
        fuse = open.copy(called = true)
        return open.interaction
    }

    fun deadline(now: Long): DeadlineState? {
        val open = fuse?.takeIf { it.seen } ?: return null
        val left = open.clock.remaining(policy)
        val until = if (running && policy != TimePolicy.Untimed) now + left else null
        return DeadlineState(open.interaction, open.clock.total(policy), left, closesAt = null, until)
    }
}

/** Registered when the last row before it has been shown. */
internal fun Playback.enqueueDeadline(interaction: Int) {
    val seconds = pack.deadlineSeconds(interaction) ?: return
    queue.add { clocks.ask(interaction, seconds * SECOND_MS) }
}

internal fun Playback.keepClock(step: Step) = clocks.keep((step.block as? Block.NeedsChoice)?.interaction)

/** Called whenever the queue rests. Nothing but the question itself may stand in front of the player. */
internal fun Playback.runClocks(live: Boolean) {
    val asked = if (current.mode == DirectorMode.IDLE) queue.isEmpty() else awaitsReturn()
    clocks.run(live && asked && !current.locked)
    showClocks()
}

/** A sheet takes the focus from the chat, and a hint then waits for it. The question is still in his hand. */
private fun Playback.awaitsReturn(): Boolean =
    current.mode == DirectorMode.WAITING_FOCUS && watching == null && clocks.seen

/** The screen moves the clock by itself. It is told only what it cannot know. */
private fun Playback.showClocks() {
    val shown = current.deadline
    val next = clocks.deadline(clock.monotonicMs())
    val deadline = if (shown != null && next?.copy(remainingMs = shown.remainingMs) == shown) shown else next
    if (deadline === shown && clocks.policy == current.timePolicy) return
    current = current.copy(timePolicy = clocks.policy, deadline = deadline)
}

internal fun Playback.changeTimePolicy(policy: TimePolicy) {
    if (clocks.policy == policy) return
    interrupt()
    clocks.policy = policy
    showClocks()
}
