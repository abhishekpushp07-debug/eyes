package studio.apps.chat.proof

/** Derived only from visible changes for the submitted interaction. Never pass option metadata. */
internal data class ReplyTiming(
    val normalMs: Long,
    val caughtMs: Long,
    val quickMs: Long,
)

internal enum class ReplyCue { QuietConfirm, Reject, Silent }

internal class ProofFeedback(
    private val timing: ReplyTiming,
) {
    private var waiting: ReplyCue? = null

    fun prepare(
        closed: Boolean,
        patienceLost: Boolean,
    ): Long {
        // Exhaustion closes the interaction too. A patience loss must take precedence.
        waiting =
            when {
                patienceLost -> ReplyCue.Reject
                closed -> ReplyCue.QuietConfirm
                else -> ReplyCue.Silent
            }
        return when (waiting) {
            ReplyCue.QuietConfirm -> timing.caughtMs
            ReplyCue.Reject -> timing.quickMs
            else -> timing.normalMs
        }
    }

    fun onFirstReply(): ReplyCue {
        val cue = waiting ?: ReplyCue.Silent
        waiting = null
        return cue
    }
}
