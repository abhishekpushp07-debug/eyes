package studio.surfaces

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A film for whoever has the screen read to him, or moves the phone without a finger. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames of a made-up film of ten seconds, 24 a second.
internal class StripSpokenTest : FilmHands() {
    private fun FilmPhone.strip() = nodes().single { SemanticsActions.SetProgress in it.config }.config

    private fun FilmPhone.stands() = strip().getOrNull(SemanticsProperties.StateDescription)

    private fun FilmPhone.bar() = strip().getOrNull(SemanticsProperties.ProgressBarRangeInfo)

    @Test
    fun itSaysWhereTheFilmStandsInSecondsAndFrames() =
        page {
            assertEquals("0:00.00", stands())
            state.go(76)
            turn(2)
            assertEquals("0:03.04", stands())
            assertEquals(76f to 0f..239f, bar()?.run { current to range })
        }

    /** Or he would hear a new number with every frame. */
    @Test
    fun whileTheFilmRunsItSaysNoPlace() =
        page {
            state.toggle()
            turn(30)
            assertTrue(state.playing)
            assertNull(stands())
            assertNull(bar())
            state.toggle()
            turn(2)
            assertNotNull(stands())
        }

    @Test
    fun itIsMovedWithoutAFingerAndNeverPastTheFilm() =
        page {
            state.toggle()
            turn(10)
            for ((wanted, there) in listOf(100f to 100, 999f to 239, -5f to 0)) {
                assertEquals(true, strip()[SemanticsActions.SetProgress].action?.invoke(wanted))
                turn(2)
                assertEquals(there, state.frame)
                assertFalse(state.playing)
            }
        }

    /** Its first and its last frame belong to a moment. Between two the picture says what a touch does. */
    @Test
    fun thePictureSaysWhatIsSeenInThisFrame() =
        page {
            val van = "A van stands at the gate"
            val two = "Two people"
            val told = listOf(59 to "Play", 60 to van, 80 to van, 81 to "Play", 149 to "Play", 150 to two, 170 to two)
            for ((frame, words) in told + (171 to "Play")) {
                state.go(frame)
                turn(2)
                assertEquals("frame $frame", words, nodes().first { it.clickable }.said)
            }
        }
}
