package studio.apps.recorder.live

import studio.kernel.ThreadId

/** Bound once to the exact selected take on the serial writer. No notice body enters the transcript. */
internal class ArrivalsWhileLive(
    private val live: LiveRecording,
    private val appendMarker: (seq: Long, context: ThreadId, offsetMs: Long) -> Boolean,
    private val banner: (ThreadId) -> Unit,
) {
    private var publishing = false

    /** The selector orders and commits the marker before any banner. No retry on ambiguous delivery. */
    fun notice(frame: LiveRecording.Frame, seq: Long, context: ThreadId, offsetMs: Long): Boolean {
        if (publishing || frame !== live.frame() || context == frame.state.thread) return false
        if (seq < 0 || offsetMs < frame.state.elapsedMs) return false
        publishing = true
        try {
            if (!appendMarker(seq, context, offsetMs)) return false
            banner(context)
            return true
        } finally {
            publishing = false
        }
    }

    /** Only a line waits for focus. Keep sampling LiveRecording.timeMs even while the director waits. */
    fun canStartLine(frame: LiveRecording.Frame, next: ThreadId, focused: ThreadId?): Boolean =
        !publishing && frame === live.frame() && next == focused
}
