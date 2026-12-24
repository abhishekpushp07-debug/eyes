package studio.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.search.Location
import studio.engine.search.SearchEntry
import studio.engine.search.SearchField
import studio.engine.search.SearchIndex
import studio.kernel.Fold
import studio.kernel.StoryInstant
import java.lang.ref.Reference

internal const val SEASON_SIZE = 5_000
private const val FIRST = 0
private const val WORDS = 14
private const val VOCABULARY = 3_001
private const val THREADS = 3
private const val STEP = 71
private const val STRIDE = 101
private const val MAX_BYTES = 3_000_000L
private const val COPIES = 3
private const val ZERO_BYTES = 0L

internal fun syntheticField(id: Int): Pair<SearchEntry<Int>, String> {
    val location = Location(id % THREADS, id.toLong(), SearchField.MESSAGE)
    val words = List(WORDS) { position -> "t${(id * STEP + position * STRIDE) % VOCABULARY}" }
    return SearchEntry(location, StoryInstant(id.toLong())) to words.joinToString(" ")
}

internal fun syntheticIndex(): SearchIndex<Int> =
    SearchIndex.rebuild((FIRST until SEASON_SIZE).asSequence().map(::syntheticField))

class SearchIndexTest {
    @Test
    fun incrementalResultsMatchScanAndEarlierSnapshotsStayUnchanged() {
        val corpus = List(SEASON_SIZE, ::syntheticField)
        var index = SearchIndex.empty<Int>()
        val snapshot = index
        corpus.forEach { (entry, text) -> index = index.plus(entry, text) }
        val folded = corpus.map { (entry, text) -> entry to Fold.tokens(text) }
        listOf("t", "t1", "t22", "t243", "t3000", "t3001", "x").forEach { token ->
            listOf(false, true).forEach { prefix ->
                val expected =
                    folded
                        .filter { (_, words) -> words.any { if (prefix) it.startsWith(token) else it == token } }
                        .map { it.first.location.seq }
                val hits = mutableListOf<Long>()
                index.candidates(token, prefix) { hits.add(it.entry.location.seq) }
                assertEquals(expected, hits.sorted())
            }
        }
        snapshot.candidates("t", true) { error("Earlier snapshot changed") }
    }

    @Test
    fun finishedEpisodesAreLoadedOnlyOnFirstLookupAndSharedAcrossAppends() {
        val earlier = syntheticField(FIRST).first
        val current = syntheticField(FIRST.inc()).first
        val calls = mutableListOf<Unit>()
        val original = SearchIndex.empty<Int>()
        val history =
            original.withHistory {
                calls.add(Unit)
                sequenceOf(earlier to "old")
            }
        val live = history.plus(current, "new")
        assertTrue(calls.isEmpty())
        val hits = mutableListOf<SearchEntry<Int>>()
        live.candidates("old", false) { hits.add(it.entry) }
        original.candidates("old", false) { error("The original snapshot acquired history") }
        history.candidates("new", false) { error("Archive contains a later reveal") }
        assertEquals(listOf(earlier), hits)
        assertEquals(
            listOf(earlier, current).size,
            live.countBetween(checkNotNull(earlier.at), checkNotNull(current.at)),
        )
        assertEquals(listOf(Unit), calls)
    }

    @Test
    fun repeatedTokensProduceJustOnePostingPerField() {
        val entry = syntheticField(SEASON_SIZE).first
        val first = SearchIndex.empty<Int>().plus(entry, "a a a aa")
        val later = first.plus(entry.copy(at = StoryInstant(SEASON_SIZE.inc().toLong())), "b")
        val hits = mutableListOf<SearchEntry<Int>>()
        first.candidates("a", false) { hits.add(it.entry) }
        first.candidates("a", true) { hits.add(it.entry) }
        first.candidates("b", true) { error("Earlier snapshot changed") }
        later.candidates("b", false) { hits.add(it.entry) }
        assertEquals(listOf(entry, entry, entry.copy(at = StoryInstant(SEASON_SIZE.inc().toLong()))), hits)
    }

    @Test
    fun retainedHeapFitsSeasonBudget() {
        syntheticIndex()
        val baseline = usedHeap()
        val copies = List(COPIES) { syntheticIndex() }
        val delta = (usedHeap() - baseline) / COPIES
        Reference.reachabilityFence(copies)
        System.out.printf("search_heap_bytes_per_index=%d%n", delta)
        assertTrue("Measured heap delta $delta bytes", delta > ZERO_BYTES && delta < MAX_BYTES)
    }

    private fun usedHeap(): Long {
        val runtime = Runtime.getRuntime()
        runtime.gc()
        return runtime.totalMemory() - runtime.freeMemory()
    }
}
