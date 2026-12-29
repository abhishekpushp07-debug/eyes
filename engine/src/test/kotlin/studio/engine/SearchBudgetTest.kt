package studio.engine

import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.search.Query
import studio.engine.search.SearchIndex
import studio.engine.search.query
import studio.testkit.Bench
import java.util.Locale

class SearchBudgetTest {
    @Test
    fun medianThreeTermsLetterAndIncrementalInsert() {
        val index = syntheticIndex()
        val (entry, text) = syntheticField(SEASON_SIZE)
        var hits = NONE
        var next: SearchIndex<Int>? = null
        val terms = Bench.ownMedianMs(WARMUPS, RUNS) { hits = index.query(Query("t0 t101 t202")).size }
        assertTrue(hits > NONE)
        val prefix = Bench.ownMedianMs(WARMUPS, RUNS) { hits = index.query(Query("t")).size }
        assertTrue(hits == SEASON_SIZE)
        val append = Bench.ownMedianMs(WARMUPS, RUNS) { next = index.plus(entry, text) }
        assertTrue(next != null && next !== index)
        System.out.printf(Locale.ROOT, "search_ms three=%.5f letter=%.5f append=%.5f%n", terms, prefix, append)
        assertTrue("Three terms took $terms ms", terms < TERMS_MS)
        assertTrue("Single prefix took $prefix ms", prefix < LETTER_MS)
        assertTrue("Insertion took $append ms", append < ADD_MS)
    }

    private companion object {
        const val WARMUPS = 15
        const val RUNS = 31
        const val NONE = 0
        const val TERMS_MS = 10.0
        const val LETTER_MS = 15.0
        const val ADD_MS = 0.2
    }
}
