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
import studio.apps.evidence.clip.ClipButton

private val sampleFilm = FilmEdition("v1", "intro", "words", "description", 10_000)

// Test-only host semantics for the app. Evidence must never depend on the app.
private class FilmRoute private constructor(
    saved: FilmSave?,
    private var edition: FilmEdition?,
    initiallyBlocked: Set<FilmInterruption>,
) {
    constructor() : this(null, sampleFilm, emptySet())

    private val owner = FilmGate.Host("sample", saved)
    private val actions = ClipActions()
    private var retired = false
    private val blockers = initiallyBlocked.toMutableSet()
    private var delivered = saved?.visit?.delivered == true
    private var film = checkNotNull(owner.open(edition, interruptions = blockers))
    val phase get() = film.phase
    val view get() = film.view
    val wordsOn get() = film.wordsOn

    private var playback = Any()

    // A visit can pause and resume without replacing its gate. Bind both identities at registration.
    private fun playbackEvent(): () -> FilmGate? {
        if (retired || phase != FilmPhase.PLAYING) return { null }
        val interval = playback
        var pending: FilmGate? = film
        return {
            val gate = pending
            pending = null
            if (!retired && gate === film && interval === playback && phase == FilmPhase.PLAYING) gate else null
        }
    }

    val position: (Long) -> Unit
        get() {
            val current = playbackEvent()
            return { ms -> current()?.position(ms) }
        }

    fun queueCompletion(): () -> Unit {
        val current = playbackEvent()
        return {
            current()?.let { gate ->
                gate.ended()
                actions.invalidate()
            }
        }
    }

    fun save() = if (retired) null else owner.save(film)

    // Only the receiving route may publish controls, refresh the save or deliver the pending exit.
    fun handoff(next: FilmEdition? = edition): FilmRoute {
        val saved = checkNotNull(save())
        retired = true
        actions.invalidate()
        return FilmRoute(saved, next, blockers)
    }

    fun restore(next: FilmEdition? = edition) {
        if (retired) return
        actions.invalidate()
        film = checkNotNull(owner.replaceFilm(film.checkpoint(), next))
        edition = next
    }

    fun interrupt(reason: FilmInterruption, active: Boolean) {
        if (retired) return
        actions.invalidate()
        if (active) {
            if (blockers.add(reason)) playback = Any()
        } else blockers.remove(reason)
        film.interrupt(reason, active)
    }

    // A route can outlive several gates. Capture this one now and consume the request even on refusal.
    fun queueExit(): () -> FilmExit? {
        var pending: FilmGate? = film
        return {
            val gate = pending
            pending = null
            if (retired || gate !== film) null else film.takeExit()?.also {
                actions.invalidate()
                delivered = true
            }
        }
    }

    fun queueControls(): () -> List<ClipButton>? {
        if (retired) return { null }
        return actions.queue { add ->
            if (blockers.isNotEmpty()) return@queue
            if (film.canSkip) add("Skip", film::skip)
            if (film.phase == FilmPhase.OFFER) add("Resume", film::resume)
            if (delivered && edition != null) add("Replay") {
                film = checkNotNull(owner.open(edition, replayRequested = true))
                delivered = false
            }
        }
    }

    fun controls() = checkNotNull(queueControls()())

    fun button(name: String) = findButton(controls(), name)
}

class FilmActionsTest {
    private fun FilmRoute.takeExit() = queueExit()()

    private fun replayOffer(): FilmRoute = with(FilmRoute()) {
        button("Skip").activate()
        assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
        button("Replay").activate()
        position(1_234)
        handoff()
    }

    @Test fun handingOffAnOfferRetiresBothPressesAndItsDraw() {
        for (name in listOf("Skip", "Resume")) with(replayOffer()) {
            val old = button(name)
            val late = queueControls()
            val fresh = handoff()
            val offer = fresh.controls()
            old.activate()
            assertEquals(FilmPhase.OFFER, phase)
            assertNull(late())
            assertEquals(listOf("Skip", "Resume"), offer.map { it.name })
            findButton(offer, "Resume").activate()
            assertEquals(FilmPhase.PLAYING, fresh.phase)
            assertEquals(FilmView.InProgress(1_234, true), fresh.view)
            val skip = fresh.button("Skip")
            assertEquals(fresh.view, checkNotNull(fresh.save()).visit.view)
            skip.activate()
            assertEquals(FilmExit.RETURN_TO_TITLE, fresh.takeExit())
            assertNull(fresh.takeExit())
        }
    }

    @Test fun aPendingReturnTransfersOnceEvenIfTheOldHostDrainsItsQueue() = with(replayOffer()) {
        button("Skip").activate()
        val drain = queueExit()
        val fresh = handoff()
        assertEquals(listOf(null, FilmExit.RETURN_TO_TITLE, null), listOf(drain(), fresh.takeExit(), fresh.takeExit()))
    }

    @Test fun aBlockedReturnSurvivesMissingMediaAndDeliverySurvivesRestoration() = with(replayOffer()) {
        button("Skip").activate()
        interrupt(FilmInterruption.CALL, true)
        interrupt(FilmInterruption.BACKGROUND, true)
        val fresh = handoff(null)
        assertNull(fresh.takeExit())
        fresh.interrupt(FilmInterruption.CALL, false)
        assertNull(fresh.takeExit())
        fresh.interrupt(FilmInterruption.BACKGROUND, false)
        assertTrue(fresh.controls().isEmpty())
        assertEquals(FilmExit.RETURN_TO_TITLE, fresh.takeExit())
        assertNull(fresh.takeExit())
        val replay = fresh.handoff(sampleFilm)
        assertNull(replay.takeExit())
        replay.button("Replay").activate()
        assertEquals(FilmView.InProgress(0, true), replay.view)
    }

    @Test fun anInterruptedOfferTransfersWithBothBlockers() {
        for (first in FilmInterruption.entries) with(replayOffer()) {
            val second = FilmInterruption.entries.single { it != first }
            interrupt(first, true)
            interrupt(second, true)
            val fresh = handoff()
            interrupt(first, false)
            assertTrue(fresh.controls().isEmpty())
            fresh.interrupt(first, false)
            assertEquals(FilmPhase.INTERRUPTED, fresh.phase)
            assertTrue(fresh.controls().isEmpty())
            fresh.interrupt(second, false)
            val offer = fresh.controls()
            assertEquals(listOf("Skip", "Resume"), offer.map { it.name })
            findButton(offer, "Skip").activate()
            assertEquals(FilmExit.RETURN_TO_TITLE, fresh.takeExit())
        }
    }

    @Test fun aDeliveredVisitCanOnlyReplayOnTheReceivingRoute() = with(FilmRoute()) {
        button("Skip").activate()
        assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
        val stale = button("Replay")
        val next = handoff()
        val replay = next.button("Replay")
        stale.activate()
        restore()
        assertNull(save())
        assertNull(queueControls()())
        assertEquals(FilmPhase.CLOSED, phase)
        assertNull(next.takeExit())
        replay.activate()
        assertEquals(FilmView.InProgress(0, true), next.view)
    }

    @Test fun aLateDrawCannotSkipTheReplacementOrConsumeItsResume() = with(replayOffer()) {
        val oldSkip = button("Skip")
        val late = queueControls()
        restore()
        val offer = controls()
        assertEquals(listOf("Skip", "Resume"), offer.map { it.name })
        assertNull(late())
        oldSkip.activate()
        assertEquals(FilmPhase.OFFER, phase)
        findButton(offer, "Resume").activate()
        assertEquals(FilmPhase.PLAYING, phase)
        assertEquals(FilmView.InProgress(1_234, true), view)
        button("Skip").activate()
        assertEquals(FilmExit.RETURN_TO_TITLE, takeExit())
        assertNull(takeExit())
    }

    @Test fun changedOrMissingMediaRetainsThePendingReturnAndOnlyFreshReplayCanStart() {
        for (next in listOf(sampleFilm.copy(version = "v2"), null)) with(replayOffer()) {
            val resume = button("Resume")
            val late = queueControls()
            restore(next)
            resume.activate()
            assertNull(late())
            assertTrue(controls().isEmpty())
            assertEquals(FilmPhase.CLOSED, phase)
            FilmInterruption.entries.forEach { interrupt(it, true) }
            with(handoff()) {
                interrupt(FilmInterruption.CALL, false)
                assertNull(takeExit())
                interrupt(FilmInterruption.BACKGROUND, false)
                val beforeExit = queueControls()
                assertEquals(FilmExit.RETURN_TO_TITLE, takeExit())
                assertNull(beforeExit())
                assertNull(takeExit())
                if (next == null) assertTrue(controls().isEmpty())
                val fresh = handoff(sampleFilm.copy(version = "v3"))
                assertNull(fresh.takeExit())
                val stale = fresh.button("Replay")
                val draw = fresh.queueControls()
                fresh.restore()
                val replay = fresh.button("Replay")
                stale.activate()
                assertNull(draw())
                assertEquals(FilmPhase.CLOSED, fresh.phase)
                replay.activate()
                assertEquals(FilmView.InProgress(0, true), fresh.view)
            }
        }
    }

    @Test fun aNewDrawOrPressRetiresOnlyOlderRequests() = with(replayOffer()) {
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
        assertEquals(FilmPhase.PLAYING, phase)
    }

    @Test fun skipFirstThenReplayFromTheTitle() = with(FilmRoute()) {
        assertEquals("Skip", controls().first().name)
        button("Skip").activate()
        assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
        button("Replay").activate()
        assertEquals(FilmPhase.PLAYING, phase)
        assertTrue(wordsOn)
        button("Skip").activate()
        assertEquals(FilmExit.RETURN_TO_TITLE, takeExit())
    }

    @Test fun anOldOfferCannotSkipOrResumeAfterBothInterruptionsClear() {
        for (first in FilmInterruption.entries) for (name in listOf("Skip", "Resume")) with(FilmRoute()) {
            val second = FilmInterruption.entries.single { it != first }
            position(1_234)
            restore()
            val old = button(name)
            interrupt(first, true)
            interrupt(second, true)
            interrupt(first, false)
            assertEquals(FilmPhase.INTERRUPTED, phase)
            interrupt(second, false)
            old.activate()
            assertEquals(FilmPhase.OFFER, phase)
            assertEquals(FilmView.InProgress(1_234, false), view)
            assertEquals(listOf("Skip", "Resume"), controls().map { it.name })
            button("Resume").activate()
            assertEquals(FilmPhase.PLAYING, phase)
            assertTrue(wordsOn)
        }
    }

    @Test fun restorationRetiresReplayAndPreservesBothBlockers() = with(FilmRoute()) {
        button("Skip").activate()
        assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
        val stale = button("Replay")
        restore()
        stale.activate()
        assertEquals(FilmPhase.CLOSED, phase)
        button("Replay").activate()
        val before = button("Skip")
        interrupt(FilmInterruption.BACKGROUND, true)
        interrupt(FilmInterruption.CALL, true)
        restore()
        interrupt(FilmInterruption.CALL, false)
        assertTrue(controls().isEmpty())
        interrupt(FilmInterruption.BACKGROUND, false)
        before.activate()
        assertEquals(FilmPhase.OFFER, phase)
        assertTrue(wordsOn)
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
        assertEquals(FilmPhase.CLOSED, phase)
        assertNull(takeExit())
    }

    @Test fun delayedExitCannotTakeTheNextReplayOnTheSameRoute() = with(FilmRoute()) {
        button("Skip").activate()
        var late = queueExit()
        assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
        repeat(2) {
            button("Replay").activate()
            assertEquals(FilmView.InProgress(0, true), view)
            button("Skip").activate()
            val draw = queueControls()
            val fresh = queueExit()
            assertNull(late())
            assertTrue(checkNotNull(draw()).isEmpty())
            late = queueExit()
            assertEquals(FilmExit.RETURN_TO_TITLE, fresh())
            assertNull(fresh())
            assertNull(takeExit())
        }
        assertNull(late())
    }

    @Test fun restoringAClosedVisitRetiresItsQueuedReturn() {
        for (next in listOf(sampleFilm, sampleFilm.copy(version = "v2"), null)) with(replayOffer()) {
            button("Skip").activate()
            val stale = queueExit()
            restore(next)
            val fresh = queueExit()
            assertNull(stale())
            assertEquals(false, checkNotNull(save()).visit.delivered)
            assertEquals(FilmExit.RETURN_TO_TITLE, fresh())
            assertTrue(checkNotNull(save()).visit.delivered)
            assertNull(takeExit())
        }
    }

    @Test fun blockedAttemptsCannotBeReusedWhenTheLastBlockerClears() = with(replayOffer()) {
        button("Skip").activate()
        FilmInterruption.entries.forEach { interrupt(it, true) }
        val blocked = queueExit()
        assertNull(blocked())
        interrupt(FilmInterruption.CALL, false)
        val stillBlocked = queueExit()
        assertNull(stillBlocked())
        interrupt(FilmInterruption.BACKGROUND, false)
        assertNull(blocked())
        assertNull(stillBlocked())
        assertEquals(FilmExit.RETURN_TO_TITLE, takeExit())
        assertNull(takeExit())
    }

    @Test fun delayedPositionCannotAdvanceTheNextReplay() = with(FilmRoute()) {
        var previous = position
        button("Skip").activate()
        assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
        repeat(2) {
            button("Replay").activate()
            position(100)
            val fresh = position
            previous(9_000)
            previous(9_001)
            assertEquals(FilmView.InProgress(100, true), checkNotNull(save()).visit.view)
            fresh(200)
            fresh(9_002)
            assertEquals(FilmView.InProgress(200, true), view)
            previous = position
            button("Skip").activate()
            assertEquals(FilmExit.RETURN_TO_TITLE, takeExit())
            assertNull(takeExit())
        }
    }

    @Test fun restoringOrHandingOffTheSameSaveRetiresItsPositions() {
        for (transfer in listOf(false, true)) with(FilmRoute()) {
            position(100)
            val old = position
            val receiver = if (transfer) handoff() else apply { restore() }
            with(receiver) {
                val offered = position
                button("Resume").activate()
                val fresh = position
                old(9_000)
                offered(9_001)
                assertEquals(FilmView.InProgress(100, false), checkNotNull(save()).visit.view)
                fresh(200)
                assertEquals(FilmView.InProgress(200, false), view)
            }
            if (transfer) {
                assertNull(save())
                assertEquals(FilmView.InProgress(100, false), view)
            }
        }
    }

    @Test fun positionsCannotCrossAnInterruptionEvenAfterResume() {
        for (first in FilmInterruption.entries) with(FilmRoute()) {
            val second = FilmInterruption.entries.single { it != first }
            val before = position
            interrupt(first, true)
            interrupt(second, true)
            val blocked = position
            interrupt(first, false)
            val remaining = position
            interrupt(second, false)
            button("Resume").activate()
            position(100)
            before(9_000)
            blocked(9_001)
            remaining(9_002)
            assertEquals(FilmView.InProgress(100, false), checkNotNull(save()).visit.view)
        }
    }

    @Test fun aSampleSurvivesSaveAndRedrawButIsSpentEvenWhenRefused() = with(FilmRoute()) {
        val older = position
        val newer = position
        val skip = button("Skip")
        assertEquals(view, checkNotNull(save()).visit.view)
        newer(300)
        older(200)
        assertEquals(FilmView.InProgress(300, false), view)
        older(400)
        newer(500)
        assertEquals(FilmView.InProgress(300, false), view)
        position(600)
        position(700)
        assertEquals(FilmView.InProgress(700, false), view)
        skip.activate()
        assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
    }

    @Test fun aCompletionBeforeSkipCannotCloseTheReplay() = with(FilmRoute()) {
        val stale = queueCompletion()
        button("Skip").activate()
        assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
        button("Replay").activate()
        position(100)
        val finish = queueCompletion()
        val draw = queueControls()
        stale()
        stale()
        assertEquals(FilmView.InProgress(100, true), checkNotNull(save()).visit.view)
        assertNull(takeExit())
        assertEquals(listOf("Skip"), checkNotNull(draw()).map { it.name })
        val late = queueControls()
        finish()
        assertNull(late())
        assertEquals(FilmExit.RETURN_TO_TITLE, takeExit())
        val replay = button("Replay")
        finish()
        assertNull(takeExit())
        replay.activate()
        assertEquals(FilmView.InProgress(0, true), view)
    }

    @Test fun onlyPlaybackAfterResumeCanCompleteTheSameVisit() {
        for (first in FilmInterruption.entries) with(FilmRoute()) {
            val second = FilmInterruption.entries.single { it != first }
            val stale = queueCompletion()
            interrupt(first, true)
            interrupt(second, true)
            val blocked = queueCompletion()
            interrupt(first, false)
            interrupt(second, false)
            val offered = queueCompletion()
            button("Resume").activate()
            val finish = queueCompletion()
            position(100)
            stale()
            blocked()
            offered()
            assertEquals(FilmView.InProgress(100, false), checkNotNull(save()).visit.view)
            assertNull(takeExit())
            finish()
            finish()
            assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
            assertNull(takeExit())
        }
    }

    @Test fun restorationAndHandoffRetireCompletionsEvenAtTheSamePosition() {
        for (transfer in listOf(false, true)) with(FilmRoute()) {
            val old = queueCompletion()
            val receiver = if (transfer) handoff() else apply { restore() }
            receiver.button("Resume").activate()
            old()
            assertEquals(FilmView.InProgress(0, false), view)
            assertNull(receiver.takeExit())
            receiver.queueCompletion()()
            assertEquals(FilmExit.BEGIN_EPISODE, receiver.takeExit())
            assertNull(receiver.takeExit())
        }
    }

    @Test fun completionJustBeforeBackgroundRestoresOneExitAndNoOldMenu() {
        for (destination in FilmExit.entries) with(FilmRoute()) {
            if (destination == FilmExit.RETURN_TO_TITLE) {
                button("Skip").activate()
                assertEquals(FilmExit.BEGIN_EPISODE, takeExit())
                button("Replay").activate()
            }
            val finish = queueCompletion()
            val late = queueCompletion()
            val skip = button("Skip")
            val draw = queueControls()
            position(9_999)
            finish()
            val oldExit = queueExit()
            interrupt(FilmInterruption.BACKGROUND, true)
            restore()
            assertNull(takeExit())
            interrupt(FilmInterruption.BACKGROUND, false)
            assertNull(oldExit())
            assertTrue(controls().isEmpty())
            val pending = queueControls()
            assertEquals(destination, takeExit())
            assertNull(pending())
            assertNull(takeExit())

            val replay = button("Replay")
            skip.activate()
            assertNull(draw())
            replay.activate()
            late()
            assertEquals(FilmView.InProgress(0, true), view)
            assertNull(takeExit())
        }
    }
}
