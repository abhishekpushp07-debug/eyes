package studio.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.engine.reference.rank as referenceRank
import studio.engine.search.IndexedField
import studio.engine.search.Location
import studio.engine.search.SearchEntry
import studio.engine.search.SearchField
import studio.engine.search.SearchTerms
import studio.engine.search.rank

class RankParityTest {
    @Test
    fun ranksAndEveryOffsetMatchThePinnedRanker() {
        val entry = SearchEntry(Location("room", 1L, SearchField.MESSAGE), null)
        val terms = listOf(
            "", "a", "a b", "b a", "a a", "ab a", "a ab", "a b a", "a a a", "a c", "a b b", "“a b” a",
        ).map(::SearchTerms)
        val tokens = arrayOf("a", "ab", "b")
        var compared = 0
        for (length in listOf(0, 1, 2, 3, 4, 5, 63, 64, 65)) {
            var variants = 1
            repeat(minOf(length, 5)) { variants *= tokens.size }
            for (variant in 0 until variants) {
                var code = variant
                val words = Array(length) { at ->
                    if (at < length - 5) "z" else {
                        val token = tokens[code % tokens.size]
                        code /= tokens.size
                        token
                    }
                }
                val row = IndexedField(entry, words, null)
                for (query in terms) {
                    assertEquals(row.referenceRank(query), row.rank(query))
                    compared++
                }
            }
        }
        println("rank_comparisons=$compared")
    }
}
