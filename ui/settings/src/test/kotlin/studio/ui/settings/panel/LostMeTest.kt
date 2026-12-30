package studio.ui.settings.panel

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import studio.panel.LostWhy
import studio.panel.PanelLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Fixed places in a story that does not exist.
internal class LostMeTest {
    private var now: PanelLine? = line(TAPPED)
    private val written = mutableListOf<Pair<PanelLine, LostWhy?>>()
    private val kept = mutableListOf<Pair<PanelLine?, LostWhy?>>()
    private val state = LostMeState({ now }, { at, why -> kept.add(at to why) }) { at, why -> written.add(at to why) }

    private fun line(index: Int) = PanelLine(season = 1, episode = 2, line = index, edition = 1)

    private fun record(
        index: Int,
        why: LostWhy? = null,
    ): Pair<PanelLine, LostWhy?> = line(index) to why

    @Test
    fun oneTapIsOneRecordWithTheLineOfThatMoment() {
        state.tap()
        now = line(LATER)
        assertTrue(written.isEmpty(), "nothing is written while it can still be taken back")
        state.settle()
        state.settle()
        assertEquals(listOf(record(TAPPED)), written)
        assertNull(state.report)
    }

    /** Nobody promises that the app lives for six more seconds, so nothing he says waits for them. */
    @Test
    fun everythingHeSaysIsKeptAtOnce() {
        state.tap()
        assertEquals(listOf<Pair<PanelLine?, LostWhy?>>(record(TAPPED)), kept)
        now = line(LATER)
        state.because(LostWhy.WHO)
        assertEquals(record(TAPPED, LostWhy.WHO), kept.last())
        state.undo()
        assertEquals(null to null, kept.last())
        state.tap()
        state.tap()
        assertEquals(listOf(record(LATER), null to null), kept.takeLast(2))
        state.because(LostWhy.WHO)
        assertEquals(null to null, kept.last(), "a reason without a tap is nothing")
    }

    @Test
    fun theSecondTapTakesItBack() {
        state.tap()
        state.tap()
        state.settle()
        state.tap()
        state.undo()
        state.settle()
        assertTrue(written.isEmpty())
    }

    @Test
    fun aReasonIsAddedToTheSameRecord() {
        state.tap()
        state.because(LostWhy.WHO)
        now = line(LATER)
        state.because(LostWhy.TOO_MUCH)
        state.settle()
        assertEquals(listOf(record(TAPPED, LostWhy.TOO_MUCH)), written)
        state.because(LostWhy.WHO)
        state.settle()
        assertEquals(written.distinct(), written)
    }

    @Test
    fun afterTheWindowTheNextTapIsANewRecord() {
        state.tap()
        state.settle()
        now = line(LATER)
        state.tap()
        state.settle()
        assertEquals(listOf(record(TAPPED), record(LATER)), written)
    }

    @Test
    fun heHasSixSecondsAndNoMore() =
        runTest {
            state.tap()
            launch { state.settleAfter(LOST_STAY_MS) }
            delay(5_999)
            assertTrue(written.isEmpty())
            delay(2)
            assertEquals(listOf(record(TAPPED)), written)
        }

    @Test
    fun withoutALineThereIsNothingToReport() {
        now = null
        state.tap()
        assertNull(state.report)
        state.settle()
        assertTrue(written.isEmpty())
    }

    private companion object {
        const val TAPPED = 40
        const val LATER = 47
    }
}
