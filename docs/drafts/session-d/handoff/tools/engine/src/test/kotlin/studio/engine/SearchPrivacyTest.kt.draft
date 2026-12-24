package studio.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.search.Location
import studio.engine.search.Query
import studio.engine.search.SearchEntry
import studio.engine.search.SearchField
import studio.engine.search.SearchIndex
import studio.engine.search.query
import studio.kernel.Rng
import studio.kernel.StoryInstant

class SearchPrivacyTest {
    @Test
    fun syntheticRevealsNeverExposeAlternateOrFutureTokensOnRestoreOrFork() {
        repeat(SEEDS) { seed ->
            val (visible, cursor) = Rng(seed.toLong()).nextInt(LENGTH)
            val (branch, _) = cursor.nextInt(BRANCHES)
            val revealed = List(visible) { row(it, branch) }
            val before = SearchIndex.rebuild(revealed.asSequence())
            val (next, word) = row(visible, branch)
            val after = before.plus(next, word)
            assertEquals(next, after.query(Query(word)).single().entry)
            assertTrue(before.query(Query(word)).isEmpty())
            assertTrue(before.query(Query("route${branch xor OTHER}")).isEmpty())
            assertEquals(visible, before.query(Query("route$branch")).size)
            for (position in visible until LENGTH) {
                assertTrue(before.query(Query(row(position, branch).second)).isEmpty())
            }
        }
    }

    private fun row(
        position: Int,
        branch: Int,
    ): Pair<SearchEntry<Int>, String> {
        val field = SearchField.entries[position % SearchField.entries.size]
        val entry = SearchEntry(Location(branch, position.toLong(), field), StoryInstant(position.toLong()))
        return entry to "route${branch}item${position}end"
    }

    private companion object {
        const val SEEDS = 300
        const val LENGTH = 40
        const val BRANCHES = 2
        const val OTHER = 1
    }
}
