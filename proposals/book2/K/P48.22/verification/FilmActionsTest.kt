package studio.apps.evidence

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.app.film.FilmExit
import studio.app.film.FilmGate
import studio.app.film.FilmPhase
import studio.app.film.FilmView
import studio.apps.evidence.clip.ClipButton

// Test-only host semantics for the app. Evidence must never depend on the app.
class FilmActionsTest {
    @Test fun skipFirstThenReplayFromTheTitle() {
        var film = FilmGate(FilmView.New, 10_000L)
        fun controls() = buildList {
            if (film.canSkip) add(ClipButton("Skip", film::skip))
            if (film.phase == FilmPhase.OFFER) add(ClipButton("Resume", film::resume))
            if (film.phase == FilmPhase.CLOSED) {
                add(ClipButton("Replay") { film = FilmGate(film.view, 10_000L, replayRequested = true) })
            }
        }
        assertEquals("Skip", controls().first().name)
        findButton(controls(), "Skip").activate()
        assertEquals(FilmExit.BEGIN_EPISODE, film.takeExit())
        findButton(controls(), "Replay").activate()
        assertEquals(FilmPhase.PLAYING, film.phase)
        assertTrue(film.wordsOn)
        findButton(controls(), "Skip").activate()
        assertEquals(FilmExit.RETURN_TO_TITLE, film.takeExit())
    }
}
