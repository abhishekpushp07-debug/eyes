package studio.apps.chat.composer

import android.os.SystemClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.apps.chat.ChatServices
import studio.apps.chat.live.ChatPlayback
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

private const val START = 0L
private const val FIRST = 1L
private const val UNIT = 1f

/** Only the mounted version may post. Keep the optimistic display private to this thread, including on rewind. */
@Stable
internal class LiveSending(
    val playback: ChatPlayback,
    val thread: ThreadId,
    private val controls: SessionControls,
    val service: ChatServices,
    private val active: () -> Boolean,
) {
    private val owner = OpContext.InThread(thread)
    private val session = playback.session
    private var observed = session.state.value
    private var version = START
    private val guard = InputGuard(::versionOfControl)
    private var sending: SendFlow? = null
    private var reply by mutableStateOf<ChosenLine?>(null)
    private var display by mutableStateOf<SendDisplay?>(null)
    var clock by mutableLongStateOf(START)
        private set
    val path get() = display?.path
    val busy get() = display != null || reply != null
    val chosen get() = reply
    var sequence by mutableLongStateOf(START)
        private set

    private fun versionOfControl(): Long {
        val latest = session.state.value
        if (latest.view !== observed.view || latest.director.mode != observed.director.mode ||
            latest.director.focus != observed.director.focus || latest.playback != observed.playback
        ) {
            observed = latest
            version++
        }
        return version
    }

    fun drawn(): InputToken = guard.drawn()

    fun retire() = guard.invalidateControls()

    fun field(current: ComposerState): ComposerState = reply?.ready ?: display?.field ?: current

    /** What is drawn asks its own [frame]. A touch asks the story as it is now, which may be ahead. */
    fun visible(frame: SessionState = session.state.value): Boolean =
        active() && playback.project(frame).allowsControls(owner)

    // Reading is local to the mounted page. Another thread can own the next reply.
    fun canRevealHistory(): Boolean {
        if (!active()) return false
        val state = playback.current
        return !state.locked && state.gate == null && state.ending == null &&
            state.mode != DirectorMode.PAUSED && state.mode != DirectorMode.ENDED
    }

    fun canOpen(expected: SessionState): Boolean {
        val current = session.state.value
        if (!active() || !playback.owns(current)) return false
        if (expected.view !== current.view || expected.director.mode != current.director.mode) return false
        return current.director.allowsControls(owner) || current.showsDeferredProof(thread)
    }

    fun idle() {
        display = null
        reply = null
        sending = null
        sequence = START
    }

    fun pick(
        token: InputToken,
        tray: OptionTray,
        position: Int,
    ): Boolean {
        if (!visible() || busy) return false
        return GuardedControls(guard, token).option(tray, position, SystemClock.uptimeMillis())
    }

    fun project(
        frame: SessionState,
        request: BottomRequest,
    ): ProjectedBottom =
        controls.project(frame, request, thread) { line ->
            if (line.ready != null && visible()) {
                sequence = frame.view.revealed.toLong() + FIRST
                reply = line
            }
        }

    fun flyReply(
        held: ChosenLine,
        duration: Long,
    ) {
        if (held !== reply || !visible()) return idle()
        val text = held.ready?.text ?: return idle()
        clock = SystemClock.uptimeMillis()
        val flight = SendFlight(sequence, text, clock, duration, sequence)
        display = SendDisplay(ComposerState.Idle, flight)
        reply = null
    }

    fun send(
        token: InputToken,
        expected: SessionState,
        duration: Long,
        cue: () -> Unit,
        scroll: () -> Unit,
    ): Boolean {
        if (!visible() || busy) return false
        val current = session.state.value
        if (current.view !== expected.view || current.director.mode != expected.director.mode) return false
        val now = SystemClock.uptimeMillis()
        return guard.pressIfAccepted(token, now) {
            if (expected.director.composing != null) return@pressIfAccepted controls.send(expected, thread) {}
            val ready = expected.director.ready?.takeIf { it.context == owner } ?: return@pressIfAccepted false
            clock = now
            sequence = expected.view.revealed.toLong() + FIRST
            val actions = SendActions({}, {}, cue, scroll) { id -> post(expected, id) }
            val flow = SendFlow(ComposerState.Ready(ready.text), actions) { display = it }
            sending = flow
            flow.tap(now, duration)
            true
        }
    }

    private fun post(
        expected: SessionState,
        id: Long,
    ) {
        val flow = sending ?: return
        val posted =
            controls.send(expected, thread) { accepted ->
                if (sending !== flow) return@send
                when {
                    !visible() -> idle()
                    accepted -> flow.accepted(id, sequence, ComposerState.Idle)
                    else -> flow.rejected(id, SystemClock.uptimeMillis())
                }
            }
        if (!posted) flow.rejected(id, SystemClock.uptimeMillis())
    }

    fun pressed(): Boolean = display?.flight?.pressed(clock) == true

    fun advance(now: Long) {
        if (!visible()) return idle()
        clock = now
        val flow = sending
        if (flow == null) {
            if (path?.fraction(now) == UNIT) idle()
        } else {
            flow.settle(now)
            if (flow.display.path == null) idle()
        }
    }
}
