package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.search.SearchState

class SearchUiPrivacyTest {
    @Test
    fun recentQueriesComeOnlyFromCompletedInputAndStaleBranchesAreDiscarded() {
        val state = SearchState<Unit, String>(POINTS)
        val typed = mutableListOf<String>()
        repeat(POINTS) { step ->
            val text = "q$step"
            val now = step * STEP_MS
            state.change(text, Unit, now)
            val request = checkNotNull(state.takeDue(now + WAIT_MS))
            state.complete(request, emptyList())
            typed.add(text)
            assertTrue(state.results.isEmpty())
            assertEquals(typed.reversed(), state.recent)
        }
        val next = POINTS * STEP_MS
        state.change("last", Unit, next)
        val stale = checkNotNull(state.takeDue(next + WAIT_MS))
        state.clear()
        assertFalse(state.complete(stale, listOf("discarded")))
        assertTrue(state.results.isEmpty() && state.recent.isEmpty())
    }

    @Test
    fun snapshotCannotRepopulateSearchAfterTheSlotIsCleared() {
        val state = SearchState<Unit, String>(POINTS)
        state.change("typed", Unit, STEP_MS)
        val request = checkNotNull(state.takeDue(STEP_MS + WAIT_MS))
        val delayed =
            object : AbstractList<String>() {
                override val size = POINTS

                override fun get(index: Int): String {
                    state.clear()
                    return "stale"
                }
            }
        assertFalse(state.complete(request, delayed))
        assertTrue(state.results.isEmpty())
        assertTrue(state.recent.isEmpty())
    }

    private companion object {
        const val POINTS = 20
        const val STEP_MS = 100L
        const val WAIT_MS = 80L
    }
}
