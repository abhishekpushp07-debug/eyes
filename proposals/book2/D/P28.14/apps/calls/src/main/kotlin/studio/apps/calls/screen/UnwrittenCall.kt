package studio.apps.calls.screen

import studio.engine.director.CallTiming
import studio.engine.session.CallSelector
import studio.engine.session.CallState
import studio.engine.session.ContactId

/** One serial writer retains this episode's attempts outside both restorable views. */
internal class UnwrittenCall(
    private val selected: CallSelector,
    private val unansweredCycles: Int,
    private val ringing: String,
    private val noAnswer: String,
) {
    data class Interaction(val blocking: Boolean, val waitingFor: ContactId?)
    data class Row(val contact: ContactId, val storyMs: Long) {
        val muted = true
    }
    enum class Result { Shake, Hold, Started }

    /** Replace the loop on frame change. Null duration means silence. */
    class Frame(val screen: OutgoingCall, val ringbackMs: Long?)

    private val attempts = mutableMapOf<ContactId, Int>()
    private val rows = mutableListOf<Row>()
    val log get() = rows.asReversed().toList()
    private var retired = false
    private var interaction: Interaction? = null
    private var active: Frame? = null

    private fun busy() = selected.call != CallState.Idle || selected.recording != null || interaction?.blocking == true

    private fun preemptIfNeeded() {
        val contact = active?.screen?.contact ?: return
        if (busy() || interaction == null || interaction?.waitingFor == contact) active = null
    }

    val frame: Frame?
        get() {
            preemptIfNeeded()
            return active
        }

    /** Publish every selector or prompt change before handling input or rendering. */
    fun refresh(current: Interaction?) {
        interaction = current?.takeUnless { it.waitingFor?.isBlank() == true }
        preemptIfNeeded()
    }

    /** Only a fresh request from the selected host, e.g. ContactCalls.call. */
    fun press(contact: ContactId, storyMs: Long): Result {
        if (retired || contact.isBlank()) return Result.Hold
        if (frame != null || busy()) return Result.Shake
        if (interaction == null || interaction?.waitingFor == contact) return Result.Hold
        if (unansweredCycles !in 2..6 || ringing.isBlank() || noAnswer.isBlank()) return Result.Hold

        val previous = attempts[contact] ?: 0
        val duration = if (previous < 3) CallTiming.ring(false, unansweredCycles).animationMs else null
        val status = if (duration == null) noAnswer else ringing
        attempts[contact] = minOf(previous + 1, 3)
        rows.add(Row(contact, storyMs))
        active = Frame(OutgoingCall(contact, status, Surface.Screen), duration)
        return Result.Started
    }

    /** Absolute active milliseconds since this frame started, excluding time spent paused. */
    fun elapsed(source: Frame, activeMs: Long) {
        if (frame !== source || activeMs < (source.ringbackMs ?: return)) return
        active = Frame(source.screen.copy(status = noAnswer), null)
    }

    fun messageShown(source: Frame) {
        if (frame === source && source.ringbackMs == null) active = null
    }

    fun retire() {
        retired = true
        active = null
        interaction = null
        rows.clear()
        attempts.clear()
    }
}
