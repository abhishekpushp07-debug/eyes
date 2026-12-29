package studio.apps.recorder.live

/** The director owns deadlines. Only an explicit AwaitingHand(RecorderStop) permits an act. */
internal class StopControl(
    private val take: LiveRecording,
    private val actRecorderStop: (LiveRecording.Frame) -> Unit,
) {
    enum class Hand { INERT, AWAITING_RECORDER_STOP, NUDGED_RECORDER_STOP, BLOCKED }
    enum class Feedback { SHAKE, IGNORED, ACT }

    private var spent = false
    private var pulsed = false

    fun enabled(frame: LiveRecording.Frame): Boolean =
        frame === take.frame() && !spent &&
            (frame.hand == Hand.AWAITING_RECORDER_STOP || frame.hand == Hand.NUDGED_RECORDER_STOP)

    fun takePulse(frame: LiveRecording.Frame): Boolean {
        if (frame.hand != Hand.NUDGED_RECORDER_STOP || !enabled(frame) || pulsed) return false
        pulsed = true
        return true
    }

    /** Capture the rendered frame at gesture creation. Never upgrade a queued early press. */
    fun press(frame: LiveRecording.Frame): Feedback {
        if (!spent && frame.hand == Hand.INERT && frame === take.frame()) return Feedback.SHAKE
        if (!enabled(frame)) return Feedback.IGNORED
        spent = true
        actRecorderStop(frame)
        return Feedback.ACT
    }
}
