package studio.surfaces.cross

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target

internal data class CrossAttempt(
    val playback: Long,
    val index: Int,
    val misses: Int,
)

/** The conversation can temporarily replace the board. Retain the player's last submission, and what he has laid since. */
internal class CrossRetry {
    /** What lies on the board now. [left] is what lay there when the board was last taken off the screen, by its names. */
    class Draft(
        val attempt: CrossAttempt,
        private val left: List<String> = emptyList(),
    ) {
        var current: CrossState<ClaimId, Target>? = null

        /** What he could choose from. Each row has the name under which it is found again. */
        var rows: List<EvidenceRow> = emptyList()

        /** The question, the sentence and what lies in each place. Never the words of a message. */
        private fun names(): List<String> {
            val board = current ?: return left
            val keys = rows.associate { it.target to it.key }
            val things =
                List(board.order.capacity) { place ->
                    board.order
                        .at(place)
                        ?.let(keys::get)
                        .orEmpty()
                }
            return listOf(attempt.index.toString(), board.selected?.value.orEmpty()) + things
        }

        internal fun laid(evidence: List<EvidenceRow>): Submission? {
            current?.let { return it.snapshot(attempt) }
            if (left.firstOrNull() != attempt.index.toString()) return null
            val things = evidence.associate { it.key to it.target }
            val sentence = left[SENTENCE].takeIf(String::isNotEmpty)?.let(::ClaimId)
            return Submission(attempt, sentence, left.drop(THINGS).map(things::get))
        }

        companion object {
            private const val SENTENCE = 1
            private const val THINGS = 2

            /** The attempt is the one of the board that comes back: he may have been wrong in between. */
            fun saver(attempt: CrossAttempt): Saver<Draft, Any> =
                listSaver(save = { it.names() }, restore = { Draft(attempt, it) })
        }
    }

    internal class Submission(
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

    /** Resolve against the new list so revoked evidence and retired claims can never be re-submitted. */
    fun restore(
        attempt: CrossAttempt,
        board: CrossState<ClaimId, Target>,
        evidence: List<EvidenceRow>,
        draft: Draft? = null,
    ): Boolean {
        val wrong = previous?.takeIf { it.attempt.playback == attempt.playback && it.attempt.index == attempt.index }
        val live = draft?.takeIf { it.attempt == attempt }
        // Whatever he has laid since he was wrong is newer than what was wrong.
        val saved = live?.laid(evidence) ?: wrong ?: return false
        saved.claim?.let(board::choose)
        saved.slots.forEachIndexed { slot, selection ->
            val current = evidence.firstOrNull { it.target == selection }
            if (current != null) board.order.set(slot, current.target)
        }
        return wrong != null && attempt.misses > wrong.attempt.misses && reported != attempt
    }

    fun reported(attempt: CrossAttempt) {
        reported = attempt
    }
}

private fun CrossState<ClaimId, Target>.snapshot(attempt: CrossAttempt): CrossRetry.Submission =
    CrossRetry.Submission(attempt, selected, List(order.capacity, order::at))
