package studio.surfaces

import org.junit.Test
import studio.kernel.PinId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.surfaces.cross.CrossAttempt
import studio.surfaces.cross.CrossRetry
import studio.surfaces.cross.CrossState
import studio.surfaces.cross.identified

internal class CrossRetryTest {
    private val claims = listOf(ClaimId("earlier"), ClaimId("later"))
    private val one = Target.Pin(PinId("P01"))
    private val two = Target.Pin(PinId("P02"))
    private val available = listOf(one to "First", two to "Second").identified()
    private val original = CrossAttempt(PLAYBACK, QUESTION, NONE)
    private val again = original.copy(misses = ONCE)

    private fun blank() = CrossState<ClaimId, Target>(claims, setOf(LENGTH))

    private fun entered(): CrossRetry {
        val board = blank()
        check(board.choose(claims.last()))
        check(board.order.set(FIRST, two))
        check(board.order.set(SECOND, one))
        val retry = CrossRetry()
        check(board.commit({ Target.Sequence(it) }, Target::Against) { retry.sent(original, board) })
        return retry
    }

    @Test
    fun restoringAfterConversationPreservesClaimAndOrderThenAllowsRevision() {
        val retry = entered()
        val board = blank()
        check(retry.restore(again, board, available))
        check(board.selected == claims.last() && board.order.filled == listOf(two, one))
        check(board.canCommit && board.order.move(SECOND, FIRST))
        val changed = Target.Against(claims.last(), Target.Sequence(listOf(one, two)))
        check(board.commit({ Target.Sequence(it) }, Target::Against) { check(it == changed) })
        retry.reported(again)
        check(!retry.restore(again, blank(), available))
    }

    @Test
    fun revokedEvidenceLeavesItsOwnSlotEmptyAndDoesNotShiftAnotherSelection() {
        val board = blank()
        check(entered().restore(again, board, available.take(ONCE)))
        check(!board.canCommit && board.order.at(FIRST) == null && board.order.at(SECOND) == one)
    }

    @Test
    fun aLiveDraftKeepsOnlyVisibleSelectionsForThisQuestionAndPlayback() {
        val retry = CrossRetry()
        val previous = blank()
        check(previous.choose(claims.last()))
        check(previous.order.set(FIRST, two))
        check(previous.order.set(SECOND, one))
        val draft = CrossRetry.Draft(original)
        draft.current = previous
        val next = blank()
        check(!retry.restore(original, next, available.take(ONCE), draft))
        check(next.selected == claims.last() && next.order.at(FIRST) == null && next.order.at(SECOND) == one)
        draft.current = next
        val restored = blank()
        check(!retry.restore(original, restored, available, draft))
        check(!restored.canCommit && restored.order.at(FIRST) == null)
        val others = listOf(original.copy(index = QUESTION.inc()), original.copy(playback = PLAYBACK.inc()), again)
        others.forEach { attempt ->
            val fresh = blank()
            check(!retry.restore(attempt, fresh, available, draft))
            check(fresh.selected == null && fresh.order.filled.isEmpty())
        }
    }

    @Test
    fun otherQuestionsAndRestartedEpisodesCannotRecoverAnySelection() {
        val retry = entered()
        val blank = blank()
        val another = listOf(again.copy(index = QUESTION.inc()), again.copy(playback = PLAYBACK.inc()))
        another.forEach {
            check(!retry.restore(it, blank, available))
            check(blank.selected == null && blank.order.filled.isEmpty())
        }
    }

    private companion object {
        const val PLAYBACK = 1L
        const val QUESTION = 0
        const val NONE = 0
        const val ONCE = 1
        const val LENGTH = 2
        const val FIRST = 0
        const val SECOND = 1
    }
}
