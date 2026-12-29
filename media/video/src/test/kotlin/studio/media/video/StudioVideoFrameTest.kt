package studio.media.video

import studio.media.video.api.PlaybackState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What stands on the screen after a drag, a pause and a slow decoder. */
@Suppress("MagicNumber") // Frames and milliseconds of made-up films.
internal class StudioVideoFrameTest : VideoBench() {
    @Test
    fun whatHeSawWhenHeLiftedHisFingerIsWhatStands() {
        val film = open("yard").apply { play() }
        now += 1_000
        checkNotNull(decks.of(film)).early = 1
        film.pause()
        assertEquals(PlaybackState.Paused(25), film.state.value)
        assertEquals(listOf("load yard 0"), decks.story)
        // One more frame slipped out behind the pause: the picture goes back to the number, not the other way round.
        film.shown(26)
        assertEquals("seek yard 25", decks.story.last())
        assertEquals(25, film.frame())
    }

    @Test
    fun ofFiftySeeksInOneDragTheLastStandsOnItsFrame() {
        val film = open("yard")
        val deck = checkNotNull(decks.of(film)).apply { lazy = true }
        for (move in 1..50) {
            now += 8
            film.seekTo(move * 4)
            assertEquals(move * 4, film.frame())
            if (move % 7 == 0) deck.answer()
        }
        deck.answer()
        deck.answer()
        assertEquals("seek yard 200", decks.story.last())
        assertEquals(200, deck.shown)
        assertEquals(PlaybackState.Paused(200), film.state.value)
        val asked = decks.story.size
        assertTrue(asked in 8..11, "$asked")
        // The picture is right already: nothing more is asked for, and the film plays on from there.
        film.seekTo(200)
        assertEquals(asked, decks.story.size)
        film.play()
        now += 1_000
        assertEquals(224, film.frame())
    }

    @Test
    fun playInTheMiddleOfADragStartsWhereTheFingerWas() {
        val film = open("yard")
        val deck = checkNotNull(decks.of(film)).apply { lazy = true }
        film.seekTo(10)
        film.seekTo(120)
        film.play()
        now += 50
        deck.answer()
        now += 50
        assertEquals(122, film.frame())
        deck.answer()
        now += 1_000
        assertEquals(deck.shown, film.frame())
        assertTrue(film.frame() in 144..147, "${film.frame()}")
    }

    @Test
    fun aSlowFirstPictureDoesNotCostTheBeginning() {
        decks.slow = true
        val film = open("yard").apply { play() }
        now += 700
        assertEquals(PlaybackState.Playing, film.state.value)
        assertFalse(film.live.value)
        assertEquals(16, film.frame())
        checkNotNull(decks.of(film)).sim.picture(0)
        assertTrue(film.live.value)
        assertEquals(0, film.frame())
        now += 500
        assertEquals(12, film.frame())
    }

    @Test
    fun aDeckTooFarAheadIsBroughtBackToTheClock() {
        for ((early, stands) in listOf(2 to 26, 3 to 24, 40 to 24)) {
            val film = open("yard").apply { play() }
            now += 1_000
            checkNotNull(decks.of(film)).early = early
            film.pause()
            assertEquals(PlaybackState.Paused(stands), film.state.value)
            assertEquals(stands, decks.of(film)?.shown)
        }
    }
}
