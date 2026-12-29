package studio.ui.phone.guide

internal enum class Nudge { Pill, ProofStrip, HintLink }

/** Keep the same instance for the entire open occurrence, including a return from another app. */
internal class NudgeQuestion {
    val shown = IntArray(Nudge.entries.size)
}

/** Visibility comes from the existing owners. A pulse cannot reveal or activate a control. */
internal data class NudgeFrame(
    val stuck: Int,
    val pill: Boolean,
    val proofStrip: Boolean,
    val hintLink: Boolean,
    val onCall: Boolean = false,
    val phonesAway: Boolean = false,
    val readingHistory: Boolean = false,
    val urgent: Boolean = false,
    val motionAllowed: Boolean = true,
)

/** One per phone session. Only the presenter changes the active question. */
internal class NudgePolicy {
    var active: NudgeQuestion? = null
    private var latestMs = 0L
    private var lastPulseMs: Long? = null

    fun pulse(question: NudgeQuestion, nowMs: Long, frame: NudgeFrame): Nudge? {
        if (active !== question || nowMs < latestMs) return null
        latestMs = nowMs
        with(frame) {
            if (stuck !in 1..3 || onCall || phonesAway || readingHistory || urgent || !motionAllowed) return null
            val previous = lastPulseMs
            if (previous != null && nowMs - previous < 20_000L) return null

            var next: Nudge? = null
            var fewest = 2
            for (signal in Nudge.entries) {
                val visible = when (signal) {
                    Nudge.Pill -> pill
                    Nudge.ProofStrip -> proofStrip
                    Nudge.HintLink -> hintLink
                }
                val shown = question.shown[signal.ordinal]
                if (visible && shown < fewest) {
                    next = signal
                    fewest = shown
                }
            }
            if (next != null) {
                question.shown[next.ordinal]++
                lastPulseMs = nowMs
            }
            return next
        }
    }
}
