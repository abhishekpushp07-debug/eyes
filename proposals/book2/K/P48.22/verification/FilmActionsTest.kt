package studio.apps.evidence

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.app.film.FilmExit
import studio.app.film.FilmGate
import studio.app.film.FilmInterruption
import studio.app.film.FilmPhase
import studio.app.film.FilmView
import studio.apps.evidence.clip.ClipActions

// Test-only host semantics for the app. Evidence must never depend on the app.
private class FilmRoute {
    private val owner = FilmGate.Host(FilmView.New)
    private val actions = ClipActions()
    private val blockers = mutableSetOf<FilmInterruption>()
    private var delivered = false
    var film = checkNotNull(owner.begin(10_000L))
        private set

    fun restore() {
        actions.invalidate()
        film = checkNotNull(owner.restore(film.checkpoint(), 10_000L))
    }

    fun interrupt(reason: FilmInterruption, active: Boolean) {
        actions.invalidate()
        if (active) blockers.add(reason) else blockers.remove(reason)
        film.interrupt(reason, active)
    }

    fun takeExit() = film.takeExit()?.also { delivered = true }

    fun controls() = actions.bind { add ->
        if (blockers.isNotEmpty()) return@bind
        if (film.canSkip) add("Skip", film::skip)
        if (film.phase == FilmPhase.OFFER) add("Resume", film::resume)
        if (delivered) add("Replay") {
            film = checkNotNull(owner.begin(10_000L, replayRequested = true))
            delivered = false
        }
    }

    fun button(name: String) = findButton(controls(), name)
}

class FilmActionsTest {
    @Test fun skipFirstThenReplayFromTheTitle() = with(FilmRoute()) {
        assertEquals("Skip", controls().first().name)
        button("Skip").activate()
        assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
        button("Replay").activate()
        assertEquals(FilmPhase.PLAYING, film.phase)
        assertTrue(film.wordsOn)
        button("Skip").activate()
        assertEquals(FilmExit.RETURN_TO_TITLE, takeExit())
    }

    @Test fun anOldOfferCannotSkipOrResumeAfterBothInterruptionsClear() {
        for (first in FilmInterruption.entries) for (name in listOf("Skip", "Resume")) with(FilmRoute()) {
            val second = FilmInterruption.entries.single { it != first }
            film.position(1_234)
            restore()
            val old = button(name)
            interrupt(first, true)
            interrupt(second, true)
            interrupt(first, false)
            assertEquals(FilmPhase.INTERRUPTED, film.phase)
            interrupt(second, false)
            old.activate()
            assertEquals(FilmPhase.OFFER, film.phase)
            assertEquals(FilmView.InProgress(1_234, false), film.view)
            assertEquals(listOf("Skip", "Resume"), controls().map { it.name })
            button("Resume").activate()
            assertEquals(FilmPhase.PLAYING, film.phase)
            assertTrue(film.wordsOn)
        }
    }

    @Test fun restorationRetiresReplayAndPreservesBothBlockers() = with(FilmRoute()) {
        button("Skip").activate()
        assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
        val stale = button("Replay")
        restore()
        stale.activate()
        assertEquals(FilmPhase.CLOSED, film.phase)
        button("Replay").activate()
        val before = button("Skip")
        interrupt(FilmInterruption.BACKGROUND, true)
        interrupt(FilmInterruption.CALL, true)
        restore()
        interrupt(FilmInterruption.CALL, false)
        assertTrue(controls().isEmpty())
        interrupt(FilmInterruption.BACKGROUND, false)
        before.activate()
        assertEquals(FilmPhase.OFFER, film.phase)
        assertTrue(film.wordsOn)
        assertEquals("Skip", controls().first().name)
        button("Skip").activate()
        assertEquals(FilmExit.RETURN_TO_TITLE, takeExit())
        assertNull(takeExit())
    }

    @Test fun replayWaitsForDeliveryAndCannotRunTwice() = with(FilmRoute()) {
        button("Skip").activate()
        assertTrue(controls().isEmpty())
        interrupt(FilmInterruption.CALL, true)
        restore()
        assertNull(takeExit())
        interrupt(FilmInterruption.CALL, false)
        assertTrue(controls().isEmpty())
        assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
        val replay = button("Replay")
        replay.activate()
        button("Skip").activate()
        assertEquals(FilmExit.RETURN_TO_TITLE, takeExit())
        replay.activate()
        assertEquals(FilmPhase.CLOSED, film.phase)
        assertNull(takeExit())
    }
}
