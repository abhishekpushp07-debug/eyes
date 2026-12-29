package studio.engine.director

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
