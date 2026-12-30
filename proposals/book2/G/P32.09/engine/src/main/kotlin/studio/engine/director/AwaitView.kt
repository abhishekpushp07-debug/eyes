package studio.engine.director

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import studio.kernel.WallClock
import studio.script.model.ir.ViewCue
import studio.script.model.ir.ViewKey

/** Owned by the director alongside the queue head. All elapsed times use the active session clock. */
internal class AwaitView private constructor(
    private val cue: ViewCue,
    private var state: Saved,
    private var watching: Boolean,
    private var paused: Boolean,
) {
    data class Saved(val seq: Long, val fallbackLeftMs: Long, val watchedMs: Long)

    constructor(seq: Long, cue: ViewCue, visible: ViewKey?) :
        this(cue, Saved(seq, cue.fallback * 1000L, 0), visible == cue.target, false)

    companion object {
        /** Reload only against the verified stage in the same session. Require a fresh visibility report. */
        fun restore(seq: Long, cue: ViewCue, saved: Saved): AwaitView? {
            if (saved.seq != seq || saved.fallbackLeftMs !in 0..cue.fallback * 1000L ||
                saved.watchedMs !in 0..cue.settle * 1000L ||
                saved.watchedMs > cue.fallback * 1000L - saved.fallbackLeftMs
            ) return null
            return AwaitView(cue, saved, watching = false, paused = true)
        }
    }

    fun save(): Saved = state

    private val ready: Boolean get() = state.fallbackLeftMs == 0L || state.watchedMs == cue.settle * 1000L

    /** Call before advancing the clock, including immediately after entering the stage. */
    fun delayMs(instant: Boolean): Long? = when {
        paused -> null
        instant || ready -> 0L
        watching -> minOf(state.fallbackLeftMs, cue.settle * 1000L - state.watchedMs)
        else -> state.fallbackLeftMs
    }

    fun advance(elapsedMs: Long) {
        if (ready) return
        require(elapsedMs >= 0)
        val spent = minOf(elapsedMs, delayMs(false) ?: return)
        state = state.copy(
            fallbackLeftMs = state.fallbackLeftMs - spent,
            watchedMs = if (watching) state.watchedMs + spent else 0,
        )
    }

    /** Account for the preceding interval before changing focus. */
    fun focus(visible: ViewKey?) {
        if (paused || ready) return
        watching = visible == cue.target
        if (!watching) state = state.copy(watchedMs = 0)
    }

    fun pause() { paused = true }

    fun resume(visible: ViewKey?) {
        paused = false
        focus(visible)
    }

    fun canReveal(headSeq: Long, instant: Boolean): Boolean = headSeq == state.seq && delayMs(instant) == 0L
}

/** A single staged queue entry, driven exclusively by the director mailbox. */
internal class ViewWait private constructor(private val timer: AwaitView, private var at: Long) {
    val sampledAt: Long get() = at
    class Wake(val delayMs: Long)

    private var armed: Wake? = null
    private var retired = false
    private var sleeping: Job? = null

    private fun disarm() {
        armed = null
        sleeping?.cancel()
        sleeping = null
    }

    /** Call in the director mailbox. Only the mailbox can observe or consume the queue head. */
    fun <M> schedule(
        scope: CoroutineScope,
        clock: WallClock,
        sleeper: Sleeper,
        mailbox: SendChannel<M.() -> Unit>,
        head: () -> Int,
        visible: () -> ViewKey?,
        instant: () -> Boolean,
        reveal: () -> Unit,
    ) {
        if (retired) return
        val wake = pump(clock.monotonicMs(), head(), visible(), instant(), reveal) ?: return
        sleeping = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            sleeper.sleep(wake.delayMs)
            mailbox.trySend {
                if (accept(wake)) {
                    schedule(scope, clock, sleeper, mailbox, head, visible, instant, reveal)
                }
            }
        }
    }

    companion object {
        fun start(seq: Int, cue: ViewCue, visible: ViewKey?, now: Long): ViewWait =
            ViewWait(AwaitView(seq.toLong(), cue, visible), now)

        fun restore(seq: Int, cue: ViewCue, saved: AwaitView.Saved, now: Long): ViewWait? =
            AwaitView.restore(seq.toLong(), cue, saved)?.let { ViewWait(it, now) }
    }

    private fun account(now: Long) {
        if (now <= at) return
        timer.advance(now - at)
        at = now
    }

    fun focus(now: Long, visible: ViewKey?) {
        if (retired) return
        account(now)
        timer.focus(visible)
    }

    fun checkpoint(now: Long): AwaitView.Saved? {
        if (retired) return null
        account(now)
        return timer.save()
    }

    fun pause(now: Long) {
        if (retired) return
        account(now)
        timer.pause()
        disarm()
    }

    fun resume(now: Long, visible: ViewKey?) {
        if (retired) return
        account(now)
        timer.resume(visible)
    }

    fun retire() {
        retired = true
        disarm()
    }

    /** Pump after a visibility, pace or lifecycle command. Null means no new sleeper. */
    fun pump(now: Long, head: Int, visible: ViewKey?, instant: Boolean, reveal: () -> Unit): Wake? {
        if (retired) return null
        if (timer.save().seq != head.toLong()) {
            retire()
            return null
        }
        focus(now, visible)
        disarm()
        val delay = timer.delayMs(instant) ?: return null
        if (delay == 0L) {
            retire()
            reveal()
            return null
        }
        return Wake(delay).also { armed = it }
    }

    /** Only a current sleeper may trigger a pump. A stale callback cannot cancel its successor. */
    fun accept(wake: Wake): Boolean {
        if (wake !== armed) return false
        disarm()
        return true
    }
}

/** A reveal in Playback's existing deque. Ordinary commands continue through the same drain loop. */
internal class ViewingStep<M>(
    val seq: Int,
    val cue: ViewCue,
    private val reveal: M.() -> Unit,
) : (M) -> Unit {
    override fun invoke(receiver: M) = receiver.reveal()
}

/** Confined to one Playback mailbox. A blocked step stays at the front until drain consumes it. */
internal class ViewingDrain<M>(
    private val queue: ArrayDeque<M.() -> Unit>,
    private val clock: WallClock,
    private val token: String,
    private val interruptTimer: (pausedAt: Long?) -> Unit,
) {
    data class Snapshot(val token: String, val cue: ViewCue, val remaining: AwaitView.Saved)

    init { require(token.isNotBlank()) }

    private var step: ViewingStep<*>? = null
    private var wait: ViewWait? = null
    private var paused = false

    private fun current(): ViewWait? {
        if (step !== queue.firstOrNull()) {
            wait?.retire()
            wait = null
            step = null
        }
        return wait
    }

    /** Use the same origin for dispatch, interruption and mailbox accounting. */
    fun timerStart(): Long = current()?.sampledAt ?: clock.monotonicMs()

    /** Active time already includes late wakes. Applying pacing credit here would subtract drift twice. */
    fun selectSleeper(ordinary: Sleeper, wait: suspend (Long) -> Unit = { delay(it) }): Sleeper {
        val armedAt = current()?.sampledAt ?: return ordinary
        return Sleeper { duration ->
            val queued = (clock.monotonicMs() - armedAt).coerceAtLeast(0L)
            if (queued < duration) wait(duration - queued)
        }
    }

    /** Only after the mailbox validates timer identity. Share the view clock with concurrent deadlines. */
    fun wakeElapsed(started: Long, scheduled: Long): Long =
        if (current() == null) scheduled else (clock.monotonicMs() - started).coerceAtLeast(0L)

    /** Drain in mailbox order, then query the host deadlines after all synchronous side effects. */
    fun pump(
        receiver: M,
        canDrain: M.() -> Boolean,
        visible: M.() -> ViewKey?,
        instant: M.() -> Boolean,
        afterStep: M.() -> Unit,
        otherDelay: M.() -> Long,
    ): Long {
        if (paused) return Long.MAX_VALUE
        while (queue.isNotEmpty() && receiver.canDrain()) {
            val delay = beforeNext(receiver.visible(), receiver.instant())
            if (delay != null) return minOf(delay, receiver.otherDelay())
            queue.removeFirst().invoke(receiver)
            receiver.afterStep()
            if (paused) return Long.MAX_VALUE
        }
        // A host gate blocks delivery, but an already reached step still observes focus changes.
        current()?.focus(clock.monotonicMs(), receiver.visible())
        return receiver.otherDelay()
    }

    /** Null allows the ordinary removeFirst/invoke. Otherwise stop drain and include this delay in nextWait. */
    fun beforeNext(visible: ViewKey?, instant: Boolean): Long? {
        val active = current()
        check(!paused)
        val head = queue.firstOrNull() as? ViewingStep<*> ?: return null
        val now = clock.monotonicMs()
        val timer = active ?: ViewWait.start(head.seq, head.cue, visible, now).also {
            step = head
            wait = it
        }
        return timer.pump(now, head.seq, visible, instant) {
            step = null
            wait = null
        }?.delayMs
    }

    /** Record the actual visibility boundary even when the mailbox still has work before pump. */
    fun visibilityChanged(visible: ViewKey?) {
        val active = current() ?: return
        active.focus(clock.monotonicMs(), visible)
        interruptTimer(null)
    }

    fun pause() {
        if (paused) return
        val boundary = clock.monotonicMs()
        current()?.pause(boundary)
        paused = true
        interruptTimer(boundary)
    }

    fun resume(visible: ViewKey?) {
        if (!paused) return
        current()?.resume(clock.monotonicMs(), visible)
        paused = false
    }

    fun capture(): Snapshot? {
        val remaining = current()?.checkpoint(clock.monotonicMs()) ?: return null
        return Snapshot(token, checkNotNull(step).cue, remaining)
    }

    /** Restore only on a rebuilt queue, before its first drain. Resume with a fresh view. */
    fun restore(saved: Snapshot): Boolean {
        val head = queue.firstOrNull() as? ViewingStep<*> ?: return false
        if (current() != null || token != saved.token || head.cue != saved.cue) return false
        wait = ViewWait.restore(head.seq, head.cue, saved.remaining, clock.monotonicMs()) ?: return false
        step = head
        paused = true
        return true
    }
}
