package studio.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.search.Location
import studio.engine.search.Query
import studio.engine.search.SearchEntry
import studio.engine.search.SearchField
import studio.engine.search.SearchFilters
import studio.engine.search.SearchIndex
import studio.engine.search.query
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId

class QueryTest {
    private val first = ThreadId("one")
    private val second = ThreadId("two")
    private val third = ThreadId("three")
    private val sender = ContactId("sender")
    private val entries =
        listOf(
            row(first, A) to "rust leaf 21.15",
            row(second, C) to "rust green leaf 21:15",
            row(third, D) to "leaf with rust",
            row(second, B) to "Rúst leaf leaf",
            row(first, E, SearchField.CAPTION) to "rust leafy",
        )
    private val index = SearchIndex.rebuild(entries.asSequence())

    @Test
    fun fiveHitsSortByQualityThenRecency() {
        assertEquals(listOf(B, A, D, C, E), ids(Query("rust leaf")))
        assertEquals(listOf(E, D, C, B, A), ids(Query("rust lea")))
        assertTrue(ids(Query("rus leaf")).isEmpty())
        assertEquals(listOf(B, A), ids(Query("\"rust leaf\"")))
        assertEquals(listOf(B), ids(Query("“rust leaf leaf”")))
        assertEquals(listOf(C), ids(Query("rust \"green leaf\"")))
    }

    @Test
    fun accentsTimesAndOffsetsUseTheSameFoldingAsIndexing() {
        assertEquals(listOf(C, A), ids(Query("21.15")))
        assertEquals(ids(Query("21:15")), ids(Query("21.15")))
        val offsets = index.query(Query("RUST lea")).single { it.entry.location.seq == B }.offsets
        assertEquals(listOf(ZERO, ONE, TWO), offsets)
        assertEquals(listOf(ZERO, ONE), index.query(Query("\"rust leaf\"")).first().offsets)
    }

    @Test
    fun timeSearchIsInclusiveAcrossThreadsAndRejectsReversedBounds() {
        assertEquals(listOf(A, B, C, D), ids(Query("", StoryInstant(A), StoryInstant(D))))
        assertEquals(listOf(C, D, E), ids(Query("", from = StoryInstant(C))))
        assertTrue(ids(Query("", StoryInstant(D), StoryInstant(A))).isEmpty())
        assertTrue(ids(Query("")).isEmpty())
        assertTrue(ids(Query("!!", StoryInstant(A))).isEmpty())
        assertEquals(THREE, index.countBetween(StoryInstant(B), StoryInstant(D)))
    }

    @Test
    fun oneLetterQueryCapturesSparseOffsetsAtAndBeyondTheWordBoundary() {
        val last = Long.SIZE_BITS.dec()
        val text = List(Long.SIZE_BITS) { if (it == ZERO || it == last) "alphabet" else "beta" }.joinToString(" ")
        val fixture =
            SearchIndex
                .empty<ThreadId>()
                .plus(row(first, A), text)
                .plus(row(first, B), "$text alpha")
                .plus(row(first, C), "beta a alphabet")
        val hits = fixture.query(Query("a"))
        assertEquals(listOf(C, B, A), hits.map { it.entry.location.seq })
        assertEquals(listOf(ONE, TWO), hits.first().offsets)
        assertEquals(listOf(ZERO, last, Long.SIZE_BITS), hits[ONE].offsets)
        assertEquals(listOf(ZERO, last), hits.last().offsets)
    }

    @Test
    fun allFiltersIntersect() {
        val filter = SearchFilters(setOf(first), setOf(sender), setOf(SearchField.CAPTION))
        assertEquals(listOf(E), ids(Query("leaf", filters = filter)))
        assertTrue(ids(Query("leaf", filters = filter.copy(contexts = setOf(second)))).isEmpty())
        assertTrue(ids(Query("leaf", filters = filter.copy(senders = setOf(ContactId("other"))))).isEmpty())
    }

    private fun ids(q: Query<ThreadId>): List<Long> = index.query(q).map { it.entry.location.seq }

    private fun row(
        context: ThreadId,
        seq: Long,
        field: SearchField = SearchField.MESSAGE,
    ): SearchEntry<ThreadId> = SearchEntry(Location(context, seq, field), StoryInstant(seq), sender)

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val A = 1L
        const val B = 2L
        const val C = 3L
        const val D = 4L
        const val E = 5L
    }
}
