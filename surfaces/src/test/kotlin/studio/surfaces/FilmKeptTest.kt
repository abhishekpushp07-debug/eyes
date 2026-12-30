package studio.surfaces

import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.media.video.api.PlaybackState

/** The settings, the library or Android take the phone while a film is open in the conversation (decision 133). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames of a made-up film.
internal class FilmKeptTest : FilmConversation() {
    /** Once through the settings, and twice in a new process: what was kept is kept again. */
    @Test
    fun aFilmThatRanIsOpenAtItsPlaceAndStands() =
        conversation {
            touched()
            for (ended in listOf(false, true, true)) {
                val left = stands()
                assertEquals(PlaybackState.Playing, runs())
                comesAgain(ended)
                assertTrue("the film is gone", page().isNotEmpty())
                val rests = runs()
                assertTrue("$left, $rests", rests is PlaybackState.Paused && rests.frame in left..left + 2)
                checkNotNull(button("Play")).press()
                turn(30)
            }
        }

    @Test
    fun oneThatHeReadAsAListIsAListAndOneThatHeClosedIsClosed() =
        conversation {
            touched()
            checkNotNull(button("See it as a list")).press()
            for (ended in listOf(false, true)) {
                comesAgain(ended)
                val list = checkNotNull(button("See it as a list")) { "ended: $ended" }
                assertEquals("ended: $ended", true, list.config[SemanticsProperties.Selected])
            }
            checkNotNull(button("Back")).press()
            turn(60)
            for (ended in listOf(false, true)) {
                comesAgain(ended)
                assertTrue("ended: $ended", page().isEmpty())
            }
        }

    /** She sends the same film twice, and that is two moments of his evening (decision 133). */
    @Test
    fun theSameFilmInTwoMessagesHasTwoPlaces() {
        twice = true
        conversation {
            val left = listOf(40, 20).mapIndexed { message, turns -> watches(message, turns) }
            assertTrue("$left", left.first() > left.last() && left.last() > 0)
            for (ended in listOf(false, true)) {
                for (message in left.indices) {
                    films()[message].press()
                    turn(60)
                    comesAgain(ended)
                    assertEquals("message $message, ended: $ended", PlaybackState.Paused(left[message]), runs())
                    checkNotNull(button("Back")).press()
                    turn(60)
                }
            }
        }
    }

    /** From its first picture, and he stops it after some [turns] of the screen. */
    private fun FilmPhone.watches(
        message: Int,
        turns: Int,
    ): Int {
        films()[message].press()
        turn(turns)
        assertEquals("message $message", PlaybackState.Playing, runs())
        checkNotNull(button("Pause")).press()
        turn(5)
        return stands().also {
            checkNotNull(button("Back")).press()
            turn(60)
        }
    }
}
