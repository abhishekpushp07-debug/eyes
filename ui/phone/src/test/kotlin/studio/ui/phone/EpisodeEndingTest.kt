package studio.ui.phone

import studio.engine.world.EpisodeKey
import studio.kernel.EpisodeId
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.CatalogEntry
import studio.script.model.EpisodeSummary
import studio.script.model.SeasonSummary
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.EndingTiming
import studio.ui.phone.lock.EpisodeEnding
import studio.ui.phone.lock.continueLabel
import studio.ui.phone.notify.Arrival
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class EpisodeEndingTest {
    private val line = Arrival(7L, "last", "A", "Final")
    private val initial = EpisodeEnding(line, EndingTiming(500L, 350L, 200L))

    @Test
    fun continueUsesTheCompletedEpisodeAndFallsBackWithoutGuessingNames() {
        val base = NoticeProgram(emptyList(), true).title
        val key = EpisodeKey(base.manifest.id, SeasonId("s2"), 3)
        val item = EpisodeSummary(EpisodeId("e3"), 3, "After hours")
        val season = SeasonSummary(key.season, 2, "Second", listOf(item))
        val catalog = CatalogEntry(key.title, "Title", 1, "", null, listOf(season), base.catalog.engineApi)
        val title = base.copy(catalog = catalog, lexicon = mapOf("episode.continue" to "Go on"))
        assertEquals("3 · After hours · Go on", title.continueLabel(key))
        assertEquals("3 · Go on", title.continueLabel(key.copy(season = SeasonId("s1"))))
        assertEquals("4 · Go on", title.continueLabel(key.copy(episode = 4)))
        assertEquals("Go on", title.continueLabel(key.copy(title = TitleId("other"))))
        assertEquals("3 · Continue", base.continueLabel(key))
    }

    @Test
    fun blackAndHoldCannotBeSkipped() {
        assertEquals(initial, initial.advance(499L).state)
        val sleep = initial.advance(500L)
        assertTrue(sleep.playSleep)
        assertEquals(EndingStage.SLEEP, sleep.state.stage)
        val black = sleep.state.advance(850L)
        assertEquals(EndingStage.BLACK, black.state.stage)
        assertNull(black.state.row)
        assertEquals(black.state, black.state.advance(1_849L).state)
        assertFalse(black.state.continueTap().completeAndReturnToTitle)
        val wake = black.state.advance(1_850L)
        val held = wake.state.advance(2_050L)
        assertTrue(held.playArrival)
        assertEquals(line, held.state.row)
        assertEquals(held.state, held.state.continueTap().state)
        assertEquals(held.state, held.state.advance(4_549L).state)
        val ready = held.state.advance(4_550L)
        assertEquals(EndingStage.CONTINUE, ready.state.stage)
        assertFalse(ready.playArrival)
        val result = ready.state.continueTap()
        assertTrue(result.completeAndReturnToTitle)
        assertFalse(result.state.continueTap().completeAndReturnToTitle)
    }

    @Test
    fun firstRenderedFrameOwnsTheDeadline() {
        val wake = initial.copy(stage = EndingStage.WAKE, enteredMs = 1_850L)
        val late = wake.advance(10_000L).state
        assertEquals(12_500L, late.deadlineMs())
        assertEquals(EndingStage.HELD, late.advance(12_499L).state.stage)
    }
}
