package studio.surfaces

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.query.selectors
import studio.engine.search.PhoneSearch
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.Fold
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.FileContent
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.surfaces.search.SearchResults
import studio.surfaces.search.SearchScope
import studio.surfaces.search.SearchState
import studio.surfaces.search.SearchSurface
import studio.surfaces.search.displayText
import studio.surfaces.search.lookup

class SearchUiPrivacyTest {
    @Test
    fun twentyDistinctRevealCutsRejectFutureBranchAndUngrantedPinQueries() {
        ToolSession(::beforeComparison).use { run ->
            val navigation = SearchSurface<ThreadId> { _, _ -> error("Unexpected jump") }
            val cuts = mutableSetOf<Int>()
            val typed = mutableListOf<String>()
            SearchResults(run.session, navigation).use { page ->
                PhoneSearch(run.session, run.title).use { index ->
                    val probes = HiddenProbes(run)
                    val observer =
                        run.time.observe(run.session.state) { frame ->
                            if (cuts.size < POINTS && page.visible(frame) && cuts.add(frame.view.revealed)) {
                                // Keep virtual time at this frame while the real worker dispatcher completes.
                                runBlocking {
                                    probes.checkDates(index, frame)
                                    for (text in probes.at(frame)) {
                                        val now = typed.size * STEP_MS
                                        typed.add(text)
                                        page.change(text, SearchScope(), now)
                                        check(page.refresh(now + WAIT_MS) { index.lookup(it, frame) })
                                        check(page.rows.isEmpty() && page.emptyResponse)
                                        check(page.recent == typed.asReversed().distinct().take(RECENT))
                                    }
                                }
                            }
                        }
                    run.toSearch()
                    observer.cancel()
                    assertEquals(POINTS, cuts.size)
                    assertEquals(POINTS * PROBES, typed.size)
                }
            }
        }
    }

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
        const val PROBES = 3
        const val RECENT = 10
        const val STEP_MS = 100L
        const val WAIT_MS = 80L
    }
}

/** The oracle can inspect the pack. The lookup itself still resolves every result from the published frame. */
private class HiddenProbes(
    private val run: ToolSession,
) {
    private val later =
        run.pack.ops.filterIsInstance<Op.Say>().asReversed().flatMap {
            Fold.tokens(
                it.body.displayText(),
            )
        }
    private val skipped =
        run.pack.interactions
            .flatMap { it.options.drop(FIRST_CHOICE) }
            .flatMap { option ->
                val messages = option.outcome.filterIsInstance<Op.Say>().map { it.body.displayText() }
                messages + listOfNotNull(option.say)
            }.flatMap(Fold::tokens)
            .filterNot { it in later }
            .sortedByDescending { it.length }

    suspend fun checkDates(
        index: PhoneSearch,
        frame: SessionState,
    ) {
        val shown =
            run.session
                .revealedFiles(frame)
                ?.files
                .orEmpty()
                .mapNotNull { (it.source as? FileContent.OldChat)?.id }
        val times =
            run.title.cast.threads
                .filter { it.kind != ThreadKind.ARCHIVE || it.id in shown }
                .flatMap { frame.view.items(OpContext.InThread(it.id)) }
                .filterIsInstance<Item.Bubble>()
                .mapNotNull { it.at }
                .sorted()
        assertEquals(times.map { it.date }.distinct(), index.days())
        for ((minute, count) in times.groupingBy { it }.eachCount()) {
            assertEquals(count, index.countBetween(minute, minute))
        }
    }

    suspend fun at(frame: SessionState): List<String> {
        val visible =
            run.title.cast.threads
                .flatMap { frame.view.items(OpContext.InThread(it.id)) }
                .filterIsInstance<Item.Bubble>()
                .flatMap { Fold.tokens(it.body.displayText()) }
        val pins =
            run.session.selectors.pins
                .first()
                .held

        fun absent(word: String) = word.isNotBlank() && visible.none { it.startsWith(word) }
        val future = later.first(::absent)
        val alternate = skipped.first(::absent)
        val ungranted = run.pack.pins.first { it.id !in pins && Fold.tokens(it.title).any(::absent) }
        return listOf(future, alternate, ungranted.title)
    }

    private companion object {
        const val FIRST_CHOICE = 1
    }
}
