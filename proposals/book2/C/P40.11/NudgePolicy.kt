package studio.ui.phone.guide

internal enum class Nudge { Pill, ProofStrip, HintLink }

/** A short-lived presenter. The phone keeps the counts when this handle expires. */
internal class NudgeQuestion(val prompt: Any, private val presentation: Any) {
    private var hidden = false

    fun visible(view: Any?): Boolean {
        if (view == null) hidden = true
        return !hidden && presentation === view
    }

    fun canRestore(view: Any) = !hidden || presentation !== view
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

/** One per phone session. Only the serialized owner selects and releases questions. */
internal class NudgePolicy {
    private class Budget(val owner: Any, val interaction: Int, val occurrence: Long) {
        val shown = IntArray(Nudge.entries.size)
        var presenter: NudgeQuestion? = null
        fun matches(token: Any, id: Int, number: Long) = owner === token && interaction == id && occurrence == number
    }

    private val open = mutableListOf<Budget>()
    private var active: Budget? = null
    private var latestMs = 0L
    private var lastPulseMs: Long? = null

    /** The verified player/title/revision token survives a change of prompt. */
    fun select(owner: Any, interaction: Int, occurrence: Long, prompt: Any, presentation: Any?): NudgeQuestion? {
        if (presentation == null) return null
        val budget = open.firstOrNull { it.matches(owner, interaction, occurrence) }
            ?: Budget(owner, interaction, occurrence).also { open.add(it) }
        active?.presenter = null
        active = budget
        return NudgeQuestion(prompt, presentation).also { budget.presenter = it }
    }

    /** Leave the budget open for navigation. Release it only after a terminal answer or reset. */
    fun leave(question: NudgeQuestion, finished: Boolean = false) {
        val budget = active ?: return
        if (budget.presenter !== question) return
        budget.presenter = null
        active = null
        if (finished) open.remove(budget)
    }

    /** Only the writer can confirm an answer to a question that is no longer selected. */
    fun finish(owner: Any, interaction: Int, occurrence: Long) {
        val budget = open.firstOrNull { it.matches(owner, interaction, occurrence) } ?: return
        if (active === budget) active = null
        open.remove(budget)
    }

    fun reset(owner: Any) {
        if (active?.owner === owner) active = null
        open.removeAll { it.owner === owner }
    }

    fun restore(
        question: NudgeQuestion, prompt: Any, interaction: Int, occurrence: Long, presentation: Any?
    ): NudgeQuestion? {
        val budget = active ?: return null
        if (budget.presenter !== question || question.prompt !== prompt || presentation == null) return null
        if (!question.canRestore(presentation) || budget.interaction != interaction || budget.occurrence != occurrence) {
            return null
        }
        return NudgeQuestion(prompt, presentation).also { budget.presenter = it }
    }

    /** Read the live presentation at dispatch, before any frame can advance the phone clock. */
    fun pulse(question: NudgeQuestion, presentation: Any?, nowMs: Long, frame: NudgeFrame): Nudge? {
        val budget = active ?: return null
        if (budget.presenter !== question || !question.visible(presentation) || nowMs < latestMs) return null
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
                val shown = budget.shown[signal.ordinal]
                if (visible && shown < fewest) {
                    next = signal
                    fewest = shown
                }
            }
            if (next != null) {
                budget.shown[next.ordinal]++
                lastPulseMs = nowMs
            }
            return next
        }
    }
}
