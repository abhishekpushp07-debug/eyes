package studio.panel

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GroupCountsTest {
    private val yes = setOf("yes")
    private val both = setOf("hint", "yes")
    private val silent = emptySet<String>()
    private val four = GroupCounts.SMALLEST.dec()

    private fun players(
        first: Set<String>,
        others: Int,
        rest: Set<String> = silent,
    ) = listOf(first) + List(others) { rest }

    @Test
    fun fourPlayersGiveNothingAndFiveGiveCounts() {
        assertNull(GroupCounts.over(players(yes, others = four.dec())))
        val counts = assertNotNull(GroupCounts.over(players(yes, others = four)))
        assertEquals("5: {yes=1}", counts.toString())
        assertEquals(counts.players, GroupCounts.SMALLEST)
        assertEquals(counts.of("yes").dec(), counts.of("never asked"))
    }

    @Test
    fun theMostFrequentAnswerComesFirst() {
        val counts = assertNotNull(GroupCounts.over(players(yes, others = GroupCounts.SMALLEST, rest = both)))
        assertEquals("6: {yes=6, hint=5}", counts.toString())
        assertEquals(listOf("yes", "hint"), counts.answers)
    }

    @Test
    fun oneSmallPartHidesTheWholeSplit() {
        val large = players(yes, others = GroupCounts.SMALLEST)
        val small = players(yes, others = four.dec())
        assertNull(GroupCounts.split(mapOf("hi" to large, "en" to small)))
        assertNull(GroupCounts.split(emptyMap<String, List<Set<String>>>()))
        val split = assertNotNull(GroupCounts.split(mapOf("hi" to large, "en" to small + listOf(yes))))
        assertEquals("{hi=6: {yes=1}, en=5: {yes=2}}", split.toString())
    }
}
