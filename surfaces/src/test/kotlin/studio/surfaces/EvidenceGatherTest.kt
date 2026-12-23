package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.cross.CrossState
import studio.surfaces.cross.EvidenceGather

class EvidenceGatherTest {
    @Test
    fun gatheringAndReplacingEvidenceNeverCommits() {
        val board = CrossState<String, String>(emptyList(), setOf(ONE))
        val gather = EvidenceGather(board.order)
        assertFalse(gather.find(ONE))
        assertTrue(gather.find(FIRST))
        val token = checkNotNull(gather.waiting)
        assertTrue(gather.attach(token, "message"))
        assertNull(gather.waiting)
        assertFalse(gather.attach(token, "other"))
        assertEquals(listOf("message"), board.order.filled)
        gather.find(FIRST)
        assertTrue(gather.attach(checkNotNull(gather.waiting), "thread"))
        assertEquals(listOf("thread"), board.order.filled)
        assertTrue(board.order.remove(FIRST))
        assertFalse(board.canCommit)
        assertFalse(board.waitingForReply)
    }

    @Test
    fun lateReturnsCannotOverwriteANewerSlotOrAReorderedBoard() {
        val board = CrossState<String, String>(emptyList(), setOf(TWO))
        val gather = EvidenceGather(board.order)
        gather.find(FIRST)
        val stale = checkNotNull(gather.waiting)
        gather.cancel()
        gather.find(FIRST)
        val pending = checkNotNull(gather.waiting)
        assertFalse(gather.attach(stale, "late"))
        assertTrue(gather.attach(pending, "current"))
        gather.find(ONE)
        val changed = checkNotNull(gather.waiting)
        board.order.move(FIRST, ONE)
        assertFalse(gather.attach(changed, "wrong"))
        assertEquals(listOf("current"), board.order.filled)
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val TWO = 2
    }
}
