package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.cross.CrossState

class CrossStateTest {
    private val sent = mutableListOf<String>()

    private fun submit(board: CrossState<String, String>): Boolean =
        board.commit({ it.joinToString("+") }, { claim, evidence -> "$claim/$evidence" }, sent::add)

    @Test
    fun onlyThePublishedClaimInstanceCanBecomeTheSelection() {
        val current = String(charArrayOf('x'))
        val claims = mutableListOf(current, "other")
        val board = CrossState<String, String>(claims, setOf(ONE))
        claims.add("hidden")
        assertThrows(UnsupportedOperationException::class.java) { (board.claims as MutableList<String>).add("hidden") }
        assertFalse(board.choose("hidden"))
        assertTrue(board.choose(String(charArrayOf('x'))))
        assertTrue(board.selected === current)
    }

    @Test
    fun selectedClaimAndEvidenceAreRequiredAndRetryPreservesBoth() {
        val board = CrossState<String, String>(listOf("one", "two"), setOf(ONE))
        assertFalse(submit(board))
        board.order.set(FIRST, "a")
        assertFalse(board.canCommit)
        assertFalse(board.choose("unknown"))
        assertTrue(board.choose("one"))
        assertTrue(submit(board))
        assertFalse(submit(board))
        assertFalse(board.order.set(FIRST, "b"))
        board.retry()
        assertEquals(listOf("a"), board.order.filled)
        board.choose("two")
        assertTrue(submit(board))
        assertEquals(listOf("one/a", "two/a"), sent)
    }

    @Test
    fun singleClaimIsPreselectedAndBareAndSequenceHaveNoClaimWrapper() {
        val single = CrossState<String, String>(listOf("one"), setOf(ONE))
        assertEquals("one", single.selected)
        val bare = CrossState<String, String>(emptyList(), setOf(ONE))
        bare.order.set(FIRST, "a")
        assertTrue(submit(bare))
        val sequence = CrossState<String, String>(emptyList(), setOf(TWO))
        sequence.order.set(SECOND, "b")
        sequence.order.set(FIRST, "a")
        assertTrue(submit(sequence))
        assertEquals(listOf("a", "a+b"), sent)
    }

    @Test
    fun targetBuildersAndImmediateRepliesCannotReenterTheSameCommit() {
        val board = CrossState<String, String>(listOf("one"), setOf(TWO))
        board.order.set(FIRST, "a")
        board.order.set(SECOND, "b")
        val result =
            board.commit(
                sequence = { items ->
                    assertFalse(submit(board))
                    assertFalse(board.order.remove(FIRST))
                    items.joinToString("+")
                },
                against = { claim, item ->
                    assertFalse(board.choose(claim))
                    "$claim/$item"
                },
                submit = { target ->
                    sent.add(target)
                    board.retry()
                    assertFalse(submit(board))
                },
            )
        assertTrue(result)
        assertEquals(listOf("one/a+b"), sent)
        assertTrue(board.canCommit)
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val ONE = 1
        const val TWO = 2
    }
}
