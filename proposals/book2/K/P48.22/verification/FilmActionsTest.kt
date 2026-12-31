package studio.apps.evidence

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.app.film.FilmEdition
import studio.app.film.FilmExit
import studio.app.film.FilmGate
import studio.app.film.FilmInterruption
import studio.app.film.FilmPhase
import studio.app.film.FilmSave
import studio.app.film.FilmView
import studio.apps.evidence.clip.ClipActions

private val sampleFilm = FilmEdition("v1", "intro", "words", "description", 10_000)

// Test-only host semantics for the app. Evidence must never depend on the app.
private class FilmRoute(
    saved: FilmSave? = null,
    private var edition: FilmEdition? = sampleFilm,
    initiallyBlocked: Set<FilmInterruption> = emptySet(),
) {
    private val owner = FilmGate.Host("sample", saved)
    private val actions = ClipActions()
    private val blockers = initiallyBlocked.toMutableSet()
    private var delivered = saved?.visit?.delivered == true
    var film = checkNotNull(owner.open(edition, interruptions = blockers))
        private set

    fun save() = checkNotNull(owner.save(film))

    fun restore(next: FilmEdition? = edition) {
        actions.invalidate()
        film = checkNotNull(owner.replaceFilm(film.checkpoint(), next))
        edition = next
    }

    fun interrupt(reason: FilmInterruption, active: Boolean) {
        actions.invalidate()
        if (active) blockers.add(reason) else blockers.remove(reason)
        film.interrupt(reason, active)
    }

    fun takeExit() = film.takeExit()?.also {
        actions.invalidate()
        delivered = true
    }

    fun queueControls() = actions.queue { add ->
        if (blockers.isNotEmpty()) return@queue
        if (film.canSkip) add("Skip", film::skip)
        if (film.phase == FilmPhase.OFFER) add("Resume", film::resume)
        if (delivered && edition != null) add("Replay") {
            film = checkNotNull(owner.open(edition, replayRequested = true))
            delivered = false
        }
    }

    fun controls() = checkNotNull(queueControls()())

    fun button(name: String) = findButton(controls(), name)
}

class FilmActionsTest {
    private fun saveReplay(): FilmSave = with(FilmRoute()) {
        button("Skip").activate()
        assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
        button("Replay").activate()
        film.position(1_234)
        save()
    }

    @Test fun aLateDrawCannotSkipTheReplacementOrConsumeItsResume() = with(FilmRoute(saveReplay())) {
        val oldSkip = button("Skip")
        val late = queueControls()
        restore()
        val offer = controls()
        assertEquals(listOf("Skip", "Resume"), offer.map { it.name })
        assertNull(late())
        oldSkip.activate()
        assertEquals(FilmPhase.OFFER, film.phase)
        findButton(offer, "Resume").activate()
        assertEquals(FilmPhase.PLAYING, film.phase)
        assertEquals(FilmView.InProgress(1_234, true), film.view)
        button("Skip").activate()
        assertEquals(FilmExit.RETURN_TO_TITLE, takeExit())
        assertNull(takeExit())
    }

    @Test fun changedOrMissingMediaRetainsThePendingReturnAndOnlyFreshReplayCanStart() {
        for (next in listOf(sampleFilm.copy(version = "v2"), null)) with(FilmRoute(saveReplay())) {
            val resume = button("Resume")
            val late = queueControls()
            restore(next)
            resume.activate()
            assertNull(late())
            assertTrue(controls().isEmpty())
            val pending = save()
            assertEquals(FilmPhase.CLOSED, film.phase)
            with(FilmRoute(pending, next, FilmInterruption.entries.toSet())) {
                interrupt(FilmInterruption.CALL, false)
                assertNull(takeExit())
                interrupt(FilmInterruption.BACKGROUND, false)
                val beforeExit = queueControls()
                assertEquals(FilmExit.RETURN_TO_TITLE, takeExit())
                assertNull(beforeExit())
                assertNull(takeExit())
                if (next == null) assertTrue(controls().isEmpty())
                val delivered = save()
                val fresh = FilmRoute(delivered, sampleFilm.copy(version = "v3"))
                assertNull(fresh.takeExit())
                val stale = fresh.button("Replay")
                val draw = fresh.queueControls()
                fresh.restore()
                val replay = fresh.button("Replay")
                stale.activate()
                assertNull(draw())
                assertEquals(FilmPhase.CLOSED, fresh.film.phase)
                replay.activate()
                assertEquals(FilmView.InProgress(0, true), fresh.film.view)
            }
        }
    }

    @Test fun aNewDrawOrPressRetiresOnlyOlderRequests() = with(FilmRoute(saveReplay())) {
        val early = queueControls()
        val latest = queueControls()
        assertNull(early())
        val skip = findButton(checkNotNull(latest()), "Skip")
        assertNull(latest())
        val pending = queueControls()
        skip.activate()
        assertNull(pending())
        assertEquals(FilmExit.RETURN_TO_TITLE, takeExit())
        val first = button("Replay")
        val beforeReplay = queueControls()
        first.activate()
        assertNull(beforeReplay())
        assertEquals(FilmPhase.PLAYING, film.phase)
    }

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
