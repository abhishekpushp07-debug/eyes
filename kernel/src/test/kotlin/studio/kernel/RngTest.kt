package studio.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

internal class RngTest {
    @Test
    fun splitMix64SeedOneReferenceVector() {
        var stream = Rng(SEED)
        for (expected in listOf(FIRST, SECOND, THIRD, FOURTH, FIFTH)) {
            val (actual, next) = stream.nextLong()
            assertEquals(expected.toLong(), actual)
            stream = Rng(next.state)
        }
    }

    @Test
    fun labelAndStateDetermineTheForkWithoutConsumingTheParent() {
        val stream = Rng(SEED)
        val fork = stream.fork("café")
        assertEquals(CAFE_STATE, fork.state)
        assertEquals(fork.nextLong(), stream.fork("café").nextLong())
        assertNotEquals(fork.nextLong().first, stream.fork("cafe").nextLong().first)
        assertNotEquals(fork, stream.nextLong().second.fork("café"))
        assertEquals(FIRST.toLong(), stream.nextLong().first)
    }

    @Test
    fun shufflingIsDeterministicAndPreservesItsInput() {
        val stream = Rng(SEED)
        val items = "0123456789".toList()
        val shuffled = stream.shuffled(items)
        assertEquals(items, shuffled.first.sorted())
        assertEquals("9432105768".toList(), shuffled.first)
        assertEquals(SHUFFLED_STATE, shuffled.second.state)
        assertEquals(shuffled, stream.shuffled(items))
        assertEquals("0123456789".toList(), items)
        assertEquals(emptyList<Int>() to stream, stream.shuffled(emptyList<Int>()))
    }

    @Test
    fun boundedDrawRejectsTheIncompleteBucketAndAdvancesForEachAttempt() {
        val stream = Rng(SEED)
        val (result, next) = stream.nextInt(LARGE_BOUND)
        assertEquals(ACCEPTED, result)
        assertEquals(FIFTH.toLong(), next.nextLong().first)
        assertThrows(IllegalArgumentException::class.java) { stream.nextInt(INVALID_BOUND) }
    }

    @Test
    fun pickingAdvancesOnlyForNonemptyLists() {
        val stream = Rng(SEED)
        val items = listOf("left", "right")
        val (index, next) = stream.nextInt(items.size)
        assertEquals(items[index] to next, stream.pick(items))
        assertEquals(null to stream, stream.pick(emptyList<String>()))
    }

    private companion object {
        const val SEED = 1L
        const val FIRST = 0x910a2dec89025cc1uL
        const val SECOND = 0xbeeb8da1658eec67uL
        const val THIRD = 0xf893a2eefb32555euL
        const val FOURTH = 0x71c18690ee42c90buL
        const val FIFTH = 0x71bb54d8d101b5b9uL
        const val CAFE_STATE = -5976062552626918053L
        const val SHUFFLED_STATE = -8074031068348523330L
        const val INVALID_BOUND = 0
        const val LARGE_BOUND = 1_073_741_825
        const val ACCEPTED = 954_254_152
    }
}
