package studio.apps.recorder.live

import studio.engine.query.RecordingRow
import studio.engine.session.RecorderState
import studio.kernel.ThreadId

/** Keep one instance per independently selected take, outside restorable screen state. One serial writer. */
internal class LiveRecording(
    private val thread: ThreadId,
    private val current: () -> Frame?,
    actRecorderStop: (Frame) -> Unit,
) {
    /** The writer issues a fresh frame on every selection, pause, focus, row or control change. */
    inner class Frame(
        val state: RecorderState.Live,
        val rows: List<RecordingRow>,
        val hand: StopControl.Hand,
        val startedMs: Long,
        val targetMs: Long = state.elapsedMs,
        val durationMs: Long = 0L,
    ) {
        internal val take get() = this@LiveRecording
    }

    val stop = StopControl(this, actRecorderStop)
    private var displayedMs = 0L

    /** Use the selector's immutable committed rows. Only the separate speaking signal can add a live line. */
    fun frame(): Frame? {
        val f = current() ?: return null
        if (f.take !== this || f.state.thread != thread || f.state.place.isBlank()) return null
        if (f.startedMs < 0 || f.durationMs < 0 || f.state.elapsedMs !in 0..f.targetMs) return null
        if ((f.rows.lastOrNull()?.offsetMs ?: 0L) != f.state.elapsedMs || displayedMs > f.targetMs) return null
        return f
    }

    /** Sample active director time on draw. Interpolate only to the authorized endpoint. */
    fun timeMs(frame: Frame, activeMs: Long): Long? {
        if (activeMs < 0 || frame !== frame()) return null
        val start = frame.state.elapsedMs
        val distance = frame.targetMs - start
        val elapsed = (activeMs - frame.startedMs).coerceIn(0, frame.durationMs)
        val step = if (elapsed == frame.durationMs) distance
        else (distance * (elapsed.toDouble() / frame.durationMs)).toLong().coerceAtMost(distance)
        displayedMs = maxOf(displayedMs, start + step)
        return displayedMs
    }
}
