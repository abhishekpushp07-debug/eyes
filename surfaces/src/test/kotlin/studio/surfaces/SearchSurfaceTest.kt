package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.search.SearchState
import studio.surfaces.search.SearchSurface

class SearchSurfaceTest {
    @Test
    fun publishedResultsAndHistoryCannotBeModifiedByAReader() {
        val state = SearchState<Unit, String>(LIMIT)
        val rows = mutableListOf("first", "second")
        state.change("a", Unit, DUE)
        assertTrue(state.complete(checkNotNull(state.takeDue(NEXT)), rows))
        state.change("b", Unit, NEXT)
        assertTrue(state.complete(checkNotNull(state.takeDue(FINAL)), rows))
        rows.clear()
        assertThrows(UnsupportedOperationException::class.java) { (state.results as MutableList<String>).add("hidden") }
        assertThrows(UnsupportedOperationException::class.java) { (state.recent as MutableList<String>).add("hidden") }
        assertEquals(listOf("first", "second"), state.results)
        assertEquals(listOf("b", "a"), state.recent)
    }

    @Test
    fun debounceRunsOnceAndAStaleResponseCannotReplaceLatestRows() {
        val state = SearchState<Unit, String>(LIMIT)
        "word".indices.forEach { index ->
            state.change("word".take(index.inc()), Unit, index.toLong())
            assertNull(state.takeDue(index.toLong()))
        }
        assertNull(state.takeDue(DUE.dec()))
        val request = checkNotNull(state.takeDue(DUE))
        assertEquals("word", request.text)
        assertNull(state.takeDue(DUE))
        state.complete(request, listOf("old"))
        state.change("earlier", Unit, DUE)
        val stale = checkNotNull(state.takeDue(NEXT))
        state.change("word", Unit, NEXT)
        assertEquals(listOf("old"), state.results)
        assertFalse(state.complete(stale, emptyList()))
        assertTrue(state.complete(checkNotNull(state.takeDue(FINAL)), listOf("latest")))
        assertEquals(listOf("latest"), state.results)
        assertEquals(listOf("word"), state.recent)
    }

    @Test
    fun openingAResultPreservesTheMinimizedSurface() {
        val jumps = mutableListOf<Pair<String, Long>>()
        val navigation = SearchSurface<String> { context, seq -> jumps.add(context to seq) }
        navigation.open("thread", DUE)
        assertTrue(navigation.minimized)
        assertEquals(listOf("thread" to DUE), jumps)
        navigation.restore()
        assertFalse(navigation.minimized)
    }

    private companion object {
        const val LIMIT = 4
        const val DUE = 83L
        const val NEXT = 163L
        const val FINAL = 243L
    }
}
