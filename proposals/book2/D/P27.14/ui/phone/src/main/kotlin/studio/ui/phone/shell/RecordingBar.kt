package studio.ui.phone.shell

import studio.engine.session.RecorderState
import studio.kernel.ThreadId

/** One per shell. Bind one fresh Visit on each selector or navigation change, never on clock ticks. */
internal class RecordingBar(
    private val current: () -> Visit?,
    private val openLive: (ThreadId) -> Unit,
) {
    enum class Surface { RECORDER, LOCK, OTHER }
    class Visit(val state: RecorderState, val surface: Surface)

    // A non-null indicator owns the status dot. Only a strip reserves a row below status, under banners.
    class Indicator(val strip: Strip?)
    class Strip(val place: String, val elapsedMs: Long, val tap: () -> Boolean)

    private var consumed: Visit? = null

    /** Sample the shared active recording clock on draw. No tick is published to the session. */
    fun indicator(visit: Visit, runningMs: Long? = null): Indicator? {
        val state = visit.state as? RecorderState.Live ?: return null
        if (visit !== current() || state.elapsedMs < 0 || state.place.isBlank()) return null
        return when (visit.surface) {
            Surface.RECORDER -> null
            Surface.LOCK -> Indicator(null)
            Surface.OTHER -> Indicator(Strip(state.place, maxOf(state.elapsedMs, runningMs ?: 0L)) {
                if (current() !== visit || consumed === visit) false
                else {
                    consumed = visit
                    openLive(state.thread)
                    true
                }
            })
        }
    }

    /** Animate the previous indicator as one unit only on an actual end. Clear on lock without an exit. */
    fun standardExit(previous: Visit, next: Visit): Boolean =
        current() === next && previous.surface == next.surface && previous.surface != Surface.RECORDER &&
            previous.state is RecorderState.Live && next.state == RecorderState.Idle
}
