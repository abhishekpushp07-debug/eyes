package studio.ui.phone.guide

internal enum class Nudge { Pill, ProofStrip, HintLink }

/** The prompt identifies one player's opening. Local interaction numbers alone may repeat. */
internal class NudgeQuestion(
    private val prompt: Any? = null,
    private val interaction: Int = 0,
    private val occurrence: Long = 0,
) {
    val shown = IntArray(Nudge.entries.size)
    var retired = false
        private set

    fun replace(prompt: Any, interaction: Int, occurrence: Long): NudgeQuestion? {
        if (retired || this.prompt !== prompt || this.interaction != interaction || this.occurrence != occurrence) {
            return null
        }
        retired = true
        return NudgeQuestion(prompt, interaction, occurrence).also { shown.copyInto(it.shown) }
    }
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

    /** The session clock stays on the phone while the presenter changes. */
    fun restore(question: NudgeQuestion, prompt: Any, interaction: Int, occurrence: Long): NudgeQuestion? {
        if (active !== question) return null
        return question.replace(prompt, interaction, occurrence)?.also { active = it }
    }

    fun pulse(question: NudgeQuestion, nowMs: Long, frame: NudgeFrame): Nudge? {
        if (active !== question || question.retired || nowMs < latestMs) return null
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
