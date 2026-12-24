package studio.surfaces.cross

import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target

internal data class CrossAttempt(
    val playback: Long,
    val index: Int,
    val misses: Int,
)

/** The conversation can temporarily replace the board. Retain only the player's last submission. */
internal class CrossRetry {
    /** Only the mounted question retains unsent edits. A new picker never inherits its predecessor's callback. */
    class Draft(
        val attempt: CrossAttempt,
    ) {
        var current: CrossState<ClaimId, Target>? = null
    }

    private data class Submission(
        val attempt: CrossAttempt,
        val claim: ClaimId?,
        val slots: List<Target?>,
    )

    private var previous: Submission? = null
    private var reported: CrossAttempt? = null

    fun sent(
        attempt: CrossAttempt,
        board: CrossState<ClaimId, Target>,
    ) {
        previous = board.snapshot(attempt)
    }

    private fun CrossState<ClaimId, Target>.snapshot(attempt: CrossAttempt): Submission =
        Submission(attempt, selected, List(order.capacity, order::at))

    /** Resolve against the new list so revoked evidence and retired claims can never be re-submitted. */
    fun restore(
        attempt: CrossAttempt,
        board: CrossState<ClaimId, Target>,
        evidence: List<EvidenceRow>,
        draft: Draft? = null,
    ): Boolean {
        val live = draft?.takeIf { it.attempt == attempt }?.current
        val saved = live?.snapshot(attempt) ?: previous ?: return false
        val before = saved.attempt
        if (before.playback != attempt.playback || before.index != attempt.index) return false
        saved.claim?.let(board::choose)
        saved.slots.forEachIndexed { slot, selection ->
            val current = evidence.firstOrNull { it.target == selection }
            if (current != null) board.order.set(slot, current.target)
        }
        return attempt.misses > before.misses && reported != attempt
    }

    fun reported(attempt: CrossAttempt) {
        reported = attempt
    }
}
