package studio.engine.director

import studio.engine.vm.Input
import studio.kernel.StoryInstant
import kotlin.math.roundToLong

// The current VM stores interaction ids as Int, including zero.
internal typealias InteractionId = Int

internal data class DeadlineState(
    val interaction: InteractionId,
    val totalMs: Long,
    val remainingMs: Long,
    val closesAt: StoryInstant?,
) {
    init {
        require(totalMs >= 0 && remainingMs in 0..totalMs)
    }
}

internal data class Deadline(val interaction: InteractionId, val totalMs: Long, val remainingMs: Long)

internal class DeadlineProfile(
    private val minSeconds: Double = 25.0,
    private val maxSeconds: Double = 90.0,
    private val curveSeconds: (Double) -> Double,
) {
    init {
        require(minSeconds > 0 && minSeconds <= maxSeconds && maxSeconds.isFinite())
    }

    fun bind(
        interaction: InteractionId,
        now: StoryInstant?,
        closesAt: StoryInstant?,
        allowance: Double = 1.0,
        seconds: Int? = null,
    ): DeadlineState {
        require(allowance.isFinite() && allowance > 0)
        val wait = if (seconds != null) {
            require(seconds > 0)
            seconds.toDouble()
        } else {
            requireNotNull(closesAt)
            requireNotNull(now)
            if (closesAt <= now) return DeadlineState(interaction, 0, 0, closesAt)
            val minutes = Math.subtractExact(closesAt.epochMinute, now.epochMinute)
            val value = curveSeconds(minutes.toDouble())
            require(value.isFinite())
            value.coerceIn(minSeconds, maxSeconds)
        }
        val millis = wait * 1000 * allowance
        require(millis < Long.MAX_VALUE.toDouble())
        val total = millis.roundToLong().coerceAtLeast(1)
        return DeadlineState(interaction, total, total, closesAt)
    }
}

internal enum class DeadlinePause { APP, SETTINGS, CALL }

/** An occurrence identifies one visit, including repeated visits to the same interaction. */
internal data class DeadlineSave(val occurrence: Long, val revision: Long, val wait: DeadlineState?)

/** Atomically compare the full expected save, replace it and apply any clock and VM input. */
internal interface DeadlineStore {
    val current: DeadlineSave
    fun commit(expected: DeadlineSave, next: DeadlineSave, at: StoryInstant?, input: Input?): Boolean
}

internal class DeadlineTimer private constructor(
    initial: DeadlineState,
    private val owns: () -> Boolean,
    private val write: (DeadlineState?, StoryInstant?, Input?) -> Boolean,
) {
    /** Unsaved timer for hosts that handle ordinary choices separately. */
    constructor(initial: DeadlineState, expire: (StoryInstant?, Input.Timeout) -> Boolean) :
        this(initial, { true }, { _, at, input ->
            input == null || (input is Input.Timeout && expire(at, input))
        })

    companion object {
        /** Claim a fresh revision before publishing, even if no active time has passed. */
        fun restore(occurrence: Long, store: DeadlineStore): DeadlineTimer? {
            val saved = store.current
            if (saved.occurrence != occurrence) return null
            return restore(saved, store)
        }

        /** Claim precisely the revision paired with the replayed episode. */
        fun restore(expected: DeadlineSave, store: DeadlineStore): DeadlineTimer? {
            var owned = expected
            val initial = owned.wait ?: return null
            fun write(wait: DeadlineState?, at: StoryInstant?, input: Input?): Boolean {
                val next = owned.copy(revision = Math.incrementExact(owned.revision), wait = wait)
                if (!store.commit(owned, next, at, input)) return false
                owned = next
                return true
            }
            if (!write(initial, null, null)) return null
            return DeadlineTimer(initial, { store.current == owned }) { wait, at, input ->
                wait == owned.wait || write(wait, at, input)
            }
        }
    }

    var snapshot: DeadlineState? = initial
        private set
    var run: Any? = null
        private set
    private var lastMs: Long? = null
    private var committing = false

    /** Sample all reasons together. A new or restored timer starts suspended. */
    fun lifecycle(nowMs: Long, blockers: Set<DeadlinePause>): Deadline? {
        val active = run != null
        val running = blockers.isEmpty()
        if (!sample(nowMs, running) || active == running) return null
        run = if (running) Any() else null
        val saved = checkNotNull(snapshot)
        return Deadline(saved.interaction, saved.totalMs, saved.remainingMs)
    }

    fun tick(nowMs: Long, capturedRun: Any?) {
        if (capturedRun != null && capturedRun === run) sample(nowMs, true)
    }

    fun letTimePass(nowMs: Long, capturedRun: Any?): Boolean {
        if (capturedRun == null || capturedRun !== run) return false
        sample(nowMs, true, pass = true)
        return snapshot == null
    }

    /** On the boundary expiry wins. Only the VM can accept an option. */
    fun choose(nowMs: Long, capturedRun: Any?, option: Int): Boolean {
        if (option < 0 || capturedRun == null || capturedRun !== run || !sample(nowMs, true)) return false
        return finish(null, Input.Choose(checkNotNull(snapshot).interaction, option))
    }

    /** True only while the caller still owns a positive budget. */
    private fun sample(nowMs: Long, running: Boolean, pass: Boolean = false): Boolean {
        val old = snapshot ?: return false
        val last = lastMs
        if (committing || (last != null && nowMs < last)) return false
        if (!owns()) {
            run = null
            return false
        }
        val active = run != null
        val elapsed = if (active) nowMs - checkNotNull(last) else 0L
        val left = if (pass || elapsed < 0 || elapsed >= old.remainingMs) 0 else old.remainingMs - elapsed
        lastMs = nowMs
        val next = old.copy(remainingMs = left)
        snapshot = next
        if (!running || left == 0L) run = null
        // Save zero before dispatch. A refused timeout can be retried after process death.
        if (!commit(next, null, null)) return !running && left > 0L && owns()
        if (left > 0L) return true
        if (running) finish(old.closesAt, Input.Timeout(old.interaction))
        return false
    }

    private fun finish(at: StoryInstant?, input: Input): Boolean {
        if (!commit(null, at, input)) return false
        snapshot = null
        run = null
        return true
    }

    private fun commit(wait: DeadlineState?, at: StoryInstant?, input: Input?): Boolean {
        committing = true
        try {
            return write(wait, at, input)
        } finally {
            committing = false
        }
    }
}
