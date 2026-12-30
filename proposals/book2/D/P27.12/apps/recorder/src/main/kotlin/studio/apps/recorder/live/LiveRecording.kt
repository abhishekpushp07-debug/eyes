package studio.apps.recorder.live

import studio.engine.query.RecordingRow
import studio.engine.session.RecorderState
import studio.kernel.ContactId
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
        val caption: RecordingRow? = null,
    ) {
        internal val take get() = this@LiveRecording
        init { latest = this }
    }

    val stop = StopControl(this, actRecorderStop)
    private var displayedMs = 0L
    private var latest: Frame? = null
    private var publishing = false

    /** Capture the frame and resolved line when scheduling. Commit only against that exact selector state. */
    fun speaking(
        from: Frame,
        contact: ContactId,
        line: RecordingRow,
        startedMs: Long,
        durationMs: Long,
        localContact: ContactId? = null,
        publish: (RecorderState.Live) -> RecorderState.Live?,
    ): Frame? {
        if (from !== frame() || from.state.speaking != null || startedMs < 0 || durationMs < 0) return null
        if (line.mine && contact != localContact) return null
        if (!line.matches(contact)) return null
        if (line.offsetMs < maxOf(displayedMs, from.state.elapsedMs)) return null
        publishing = true
        try {
            // The callback can issue a preview and lose focus before returning or throwing.
            val reply = runCatching { publish(from.state) }
            val focus = try {
                selected()
            } catch (failure: Throwable) {
                val original = reply.exceptionOrNull() ?: throw failure
                if (failure !== original) original.addSuppressed(failure)
                throw original
            }
            val state = reply.getOrThrow() ?: return null
            if (focus !== from || state != from.state.copy(speaking = contact)) return null
            return Frame(state, from.rows, from.hand, startedMs, line.offsetMs, durationMs, line)
        } finally {
            // The selector may already have committed, even when its reply was lost.
            if (latest === from) latest = null
            publishing = false
        }
    }

    private fun RecordingRow.matches(contact: ContactId?) =
        contact != null && text.isNotBlank() && speaker == contact.takeUnless { mine }

    private fun selected(): Frame? {
        val frame = try {
            current()
        } catch (failure: Throwable) {
            latest = null
            throw failure
        }
        // Lost focus retires the issued frame. A stale selection on this take cannot displace it.
        if (frame?.take !== this) latest = null
        return if (frame === latest) frame else null
    }

    /** Use the selector's immutable committed rows. Only the separate speaking signal can add a live line. */
    fun frame(): Frame? {
        // The writer may be binding a new frame. A reentrant read must not retire it mid-publication.
        if (publishing) return null
        val f = selected() ?: return null
        if (f.state.thread != thread || f.state.place.isBlank()) return null
        if (f.caption != null && (!f.caption.matches(f.state.speaking) || f.caption.offsetMs != f.targetMs)) return null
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
