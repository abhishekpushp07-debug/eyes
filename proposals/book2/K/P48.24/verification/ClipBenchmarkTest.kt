package studio.benchmark

import java.io.File
import studio.app.film.FilmEdition
import studio.app.film.FilmExit
import studio.app.film.FilmGate
import studio.app.film.FilmInterruption
import studio.app.film.FilmPhase
import studio.app.film.FilmView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.benchmark.ClipBenchmark.Exit
import studio.benchmark.ClipBenchmark.Opening
import studio.benchmark.ClipBenchmark.Run
import studio.benchmark.ClipBenchmark.Seek
import studio.benchmark.ClipBenchmark.Tier
import studio.benchmark.ClipBenchmark.compare
import studio.benchmark.ClipBenchmark.requests

class ClipBenchmarkTest {
    private val seeks = requests(500, 23L).map { Seek(it, it, 150_000_000) }
    private val ordinary = Run(
        phone = 2, run = 12, build = 1, tier = Tier.Reference,
        firstMovingNs = 300_000_000, seeks = seeks,
        stepFrom = 13, stepPrinted = 12, stepNs = 100_000_000,
        playbackSeconds = 60, dropped = 3,
        beforePssKiB = 500, openPssKiB = 900, closedPssKiB = 498,
        playAndStepSeconds = 600, startChargePermille = 850, endChargePermille = 842,
        startDeciC = 260, peakDeciC = 292,
        coldToFilmNs = 502_000_000, skipToLockNs = 20_000_000,
    )
    private val entry = ordinary.copy(
        phone = 1, run = 11, tier = Tier.Floor, firstMovingNs = 600_000_000,
        seeks = seeks.map { it.copy(elapsedNs = 300_000_000) }, stepNs = 200_000_000,
    )

    private fun Run.observed(
        replay: Boolean = false, exit: FilmExit? = FilmExit.BEGIN_EPISODE,
        skipAt: Long? = 1_000_000_000, exitAt: Long? = 1_010_000_000, lockAt: Long? = 1_020_000_000,
    ) = this to Opening(phone, run, build, replay, skipAt, exit?.let { Exit.valueOf(it.name) }, exitAt, lockAt)

    private val first = entry.observed().second
    private val second = ordinary.observed().second
    private fun rows(run: Run) = rows(run to second)
    private fun rows(sample: Pair<Run, Opening>) =
        compare(500, 23L, 12, entry, sample.first, first, sample.second).getValue("Everyday").rows

    private val film = FilmEdition("v1", "intro", "words", "seen", 10_000)

    private fun Run.bind(owner: FilmGate.Host, gate: FilmGate, atNs: Long = 0) =
        FilmOpening(owner, gate, phone, run, build, atNs)

    @Test fun replacementBetweenClearancesDoesNotBackdateTheSkip() {
        val owner = FilmGate.Host("fixture")
        val old = checkNotNull(owner.open(film))
        val previous = ordinary.bind(owner, old)
        old.interrupt(FilmInterruption.CALL, true)
        old.interrupt(FilmInterruption.BACKGROUND, true)
        old.interrupt(FilmInterruption.CALL, false)
        val gate = checkNotNull(owner.replaceFilm(old.checkpoint(), film.copy()))
        val bound = 1_000_000_000L
        val current = ordinary.bind(owner, gate, bound)
        current.skip(bound)
        assertEquals(FilmPhase.INTERRUPTED, gate.phase)
        gate.interrupt(FilmInterruption.BACKGROUND, false)
        current.skipFrom(previous, bound)
        current.skip(bound - 1)
        assertEquals(FilmPhase.OFFER, gate.phase)
        current.skip(bound)
        assertEquals(FilmExit.BEGIN_EPISODE, current.takeExit(bound))
        current.responsiveLock(bound + 20_000_000)
        val observed = current.forGate(gate)
        assertEquals(second.copy(exitAtNs = bound), observed)
        assertEquals(20L, rows(ordinary to observed).getValue("skipToLockMs").value)
    }

    @Test fun changedFilmKeepsItsPendingExitForTheCurrentBinding() {
        val owner = FilmGate.Host("fixture")
        val old = checkNotNull(owner.open(film))
        old.position(127)
        old.interrupt(FilmInterruption.CALL, true)
        old.interrupt(FilmInterruption.BACKGROUND, true)
        old.interrupt(FilmInterruption.BACKGROUND, false)
        val gate = checkNotNull(owner.replaceFilm(old.checkpoint(), film.copy(version = "v2")))
        assertEquals(FilmView.Closed, gate.view)
        val bound = 1_010_000_000L
        val current = ordinary.bind(owner, gate, bound)
        assertNull(current.takeExit(bound))
        gate.interrupt(FilmInterruption.CALL, false)
        assertNull(current.takeExit(bound - 1))
        assertEquals(FilmExit.BEGIN_EPISODE, current.takeExit(bound))
        assertNull(current.takeExit(bound + 1))
        current.responsiveLock(1_020_000_000)
        val observed = current.forGate(gate)
        assertEquals(second.copy(skipAtNs = null, lockAtNs = null), observed)
        assertFailsWith<IllegalArgumentException> { rows(ordinary to observed) }
    }

    @Test fun exitBeforeAcceptedSkipDoesNotConsumeNavigation() {
        val owner = FilmGate.Host("fixture")
        val gate = checkNotNull(owner.open(film))
        assertFailsWith<IllegalArgumentException> { ordinary.bind(owner, gate, -1) }
        val visit = ordinary.bind(owner, gate, 800_000_000)
        visit.skip(1_000_000_000)
        assertNull(visit.takeExit(999_999_999))
        assertEquals(FilmExit.BEGIN_EPISODE, visit.takeExit(1_010_000_000))
        visit.responsiveLock(1_020_000_000)
        assertEquals(second, visit.forGate(gate))
    }

    @Test fun automaticSkipAndReplayReachDifferentDestinations() {
        val owner = FilmGate.Host("fixture")
        val gate = checkNotNull(owner.open(film))
        val visit = ordinary.bind(owner, gate)
        visit.skip(1_000_000_000)
        assertEquals(FilmExit.BEGIN_EPISODE, visit.takeExit(1_010_000_000))
        visit.responsiveLock(1_020_000_000)
        val valid = rows(ordinary to visit.forGate(gate)).getValue("skipToLockMs")
        assertEquals(20L, valid.value)
        assertNull(valid.withinTarget)
        val exact = ordinary.copy(skipToLockNs = 20_000_001).observed(
            skipAt = 502_000_000, exitAt = 502_000_000, lockAt = 522_000_001,
        )
        assertEquals(21L, rows(exact).getValue("skipToLockMs").value)
        val next = checkNotNull(owner.open(film, replayRequested = true))
        val replay = ordinary.bind(owner, next)
        replay.skip(2_000_000_000)
        assertEquals(FilmExit.RETURN_TO_TITLE, replay.takeExit(2_010_000_000))
        replay.responsiveLock(2_020_000_000)
        val title = replay.forGate(next)
        assertTrue(title.replay)
        assertNull(title.lockAtNs)
        assertFailsWith<IllegalArgumentException> { rows(ordinary to title) }
        assertEquals(second, visit.forGate(gate))
    }

    @Test fun keepTheFirstAcceptedSkipDeliveredExitAndResponsiveLock() {
        val owner = FilmGate.Host("fixture")
        val gate = checkNotNull(owner.open(film))
        val visit = entry.bind(owner, gate)
        gate.interrupt(FilmInterruption.CALL, true)
        visit.skip(900_000_000)
        gate.interrupt(FilmInterruption.CALL, false)
        assertNull(visit.takeExit(950_000_000))
        visit.skip(1_000_000_000)
        visit.skip(1_006_000_000)
        gate.interrupt(FilmInterruption.BACKGROUND, true)
        assertNull(visit.takeExit(1_007_000_000))
        visit.responsiveLock(1_008_000_000)
        gate.interrupt(FilmInterruption.BACKGROUND, false)
        assertEquals(FilmExit.BEGIN_EPISODE, visit.takeExit(1_010_000_000))
        assertNull(visit.takeExit(1_011_000_000))
        visit.responsiveLock(1_020_000_000)
        visit.responsiveLock(1_021_000_000)
        val seed = 23L + (1L shl 48)
        val report = compare(500, seed, 12, entry, ordinary, visit.forGate(gate), second).getValue("Entry")
        assertEquals(first, report.opening)
        assertSame(visit.forGate(gate), report.opening)
        assertEquals(seed, report.seed)
        assertEquals(20L, report.rows.getValue("skipToLockMs").value)
    }

    private fun checkFirstLock(exit: Long, early: Long, valid: Long) {
        val owner = FilmGate.Host("fixture")
        val old = checkNotNull(owner.open(film))
        val stale = ordinary.bind(owner, old)
        val gate = checkNotNull(owner.replaceFilm(checkNotNull(owner.save(old)).visit, film))
        val visit = ordinary.bind(owner, gate)
        visit.skip(1_000_000_000)
        assertEquals(FilmExit.BEGIN_EPISODE, visit.takeExit(exit))
        stale.responsiveLock(valid)
        visit.responsiveLock(early)
        assertNull(visit.forGate(gate).lockAtNs)
        visit.responsiveLock(valid)
        visit.responsiveLock(valid + 1)
        val observed = visit.forGate(gate)
        assertEquals(valid, observed.lockAtNs)
        val run = ordinary.copy(skipToLockNs = valid - 1_000_000_000)
        assertEquals(1L, rows(run to observed).getValue("skipToLockMs").value)
    }

    @Test fun callbackBeforeExitDoesNotDisplaceTheFirstValidLock() {
        checkFirstLock(exit = 1_001_000_000, early = 1_000_999_999, valid = 1_001_000_000)
    }

    @Test fun zeroIntervalDoesNotDisplaceTheFirstValidLock() {
        checkFirstLock(exit = 1_000_000_000, early = 1_000_000_000, valid = 1_000_000_001)
    }

    @Test fun handoffAfterDeliveryKeepsOnlyTheFirstValidSuccessorLock() {
        val owner = FilmGate.Host("fixture")
        val gate = checkNotNull(owner.open(film))
        val visit = ordinary.bind(owner, gate)
        visit.skip(1_000_000_000)
        assertNull(visit.replaceForLock(film, 1_005_000_000))
        assertEquals(FilmExit.BEGIN_EPISODE, visit.takeExit(1_010_000_000))
        val pending = visit.forGate(gate)
        assertNull(visit.replaceForLock(film, 1_009_999_999))
        assertNull(visit.replaceForLock(film.copy(version = "v2"), 1_015_000_000))
        val (next, fresh) = checkNotNull(visit.replaceForLock(film.copy(), 1_015_000_000))
        assertNull(visit.replaceForLock(film, 1_016_000_000))
        assertFailsWith<IllegalArgumentException> { fresh.forGate(gate) }
        assertFailsWith<IllegalArgumentException> { visit.forGate(next) }
        visit.responsiveLock(1_016_000_000)
        fresh.skip(1_017_000_000)
        assertNull(fresh.takeExit(1_018_000_000))
        fresh.responsiveLock(1_014_999_999)
        assertSame(pending, fresh.forGate(next))
        assertFailsWith<IllegalArgumentException> { rows(ordinary to fresh.forGate(next)) }
        fresh.responsiveLock(1_020_000_000)
        fresh.responsiveLock(1_019_000_000)
        assertNull(fresh.replaceForLock(film, 1_021_000_000))
        assertSame(pending, visit.forGate(gate))
        assertFailsWith<IllegalArgumentException> { rows(ordinary to pending) }
        assertEquals(second, fresh.forGate(next))
        val result = rows(ordinary.copy(firstMovingNs = 300_000_001) to fresh.forGate(next))
        assertEquals(20L, result.getValue("skipToLockMs").value)
        assertNull(result.getValue("skipToLockMs").withinTarget)
        assertEquals(false, result.getValue("firstFrameMs").withinTarget)
    }

    @Test fun interruptedHandoffSharesTheObservationButNeverTheLockCallback() {
        val reasons = FilmInterruption.entries
        for (order in listOf(reasons, reasons.reversed())) {
            val owner = FilmGate.Host("fixture")
            val gate = checkNotNull(owner.open(film))
            val original = ordinary.bind(owner, gate)
            original.skip(1_000_000_000)
            assertEquals(FilmExit.BEGIN_EPISODE, original.takeExit(1_010_000_000))
            val pending = original.forGate(gate)
            for (reason in reasons) gate.interrupt(reason, true)
            val (next, current) = checkNotNull(original.replaceForLock(film, 1_015_000_000))

            fun stillWaiting() {
                assertNull(current.takeExit(1_016_000_000))
                original.responsiveLock(1_020_000_000)
                current.lockFrom(original, 1_020_000_000)
                assertSame(pending, original.forGate(gate))
                assertSame(pending, current.forGate(next))
                assertFailsWith<IllegalArgumentException> { rows(ordinary to current.forGate(next)) }
            }
            stillWaiting()
            for (reason in order) {
                next.interrupt(reason, false)
                stillWaiting()
            }
            current.responsiveLock(1_020_000_001)
            val observed = current.forGate(next)
            assertEquals(second.copy(lockAtNs = 1_020_000_001), observed)
            val result = rows(ordinary.copy(skipToLockNs = 20_000_001) to observed)
            assertEquals(21L, result.getValue("skipToLockMs").value)
            assertNull(result.getValue("skipToLockMs").withinTarget)
        }
    }

    @Test fun retiredHostCannotFinishOrTransferAnIntervalAfterReconstruction() {
        val owner = FilmGate.Host("fixture")
        val gate = checkNotNull(owner.open(film))
        val visit = ordinary.bind(owner, gate)
        visit.skip(1_000_000_000)
        assertEquals(FilmExit.BEGIN_EPISODE, visit.takeExit(1_010_000_000))
        val saved = checkNotNull(owner.save(gate))
        val pending = visit.forGate(gate)
        visit.retire()
        val restored = FilmGate.Host("fixture", saved)
        val next = checkNotNull(restored.open(film))
        val fresh = ordinary.bind(restored, next)
        visit.responsiveLock(1_020_000_000)
        fresh.responsiveLock(1_020_000_000)
        assertSame(pending, visit.forGate(gate))
        assertNull(visit.replaceForLock(film, 1_021_000_000))
        for (sample in listOf(visit.forGate(gate), fresh.forGate(next))) {
            assertFailsWith<IllegalArgumentException> { rows(ordinary to sample) }
        }
    }

    @Test fun rebuildingBetweenClearancesCannotRecoverAnIntervalFromAQueuedLock() {
        val reasons = FilmInterruption.entries
        for (order in listOf(reasons, reasons.reversed())) {
            val owner = FilmGate.Host("fixture")
            val gate = checkNotNull(owner.open(film))
            val original = ordinary.bind(owner, gate)
            original.skip(1_000_000_000)
            assertEquals(FilmExit.BEGIN_EPISODE, original.takeExit(1_010_000_000))
            for (reason in reasons) gate.interrupt(reason, true)
            val (next, current) = checkNotNull(original.replaceForLock(film, 1_015_000_000))
            val pending = current.forGate(next)
            assertEquals(second.copy(lockAtNs = null), pending)
            next.interrupt(order.first(), false)
            val saved = checkNotNull(owner.save(next))
            current.retire()

            val restored = FilmGate.Host("fixture", saved)
            val remaining = order.last()
            val rebuilt = checkNotNull(restored.open(film, interruptions = setOf(remaining)))
            val fresh = ordinary.bind(restored, rebuilt)
            assertEquals(saved, restored.save(rebuilt))
            fresh.lockFrom(current, 1_018_000_000)
            rebuilt.interrupt(remaining, false)
            assertNull(fresh.takeExit(1_019_000_000))
            current.responsiveLock(1_019_999_999)
            fresh.lockFrom(current, 1_019_999_999)
            fresh.responsiveLock(1_020_000_000)
            assertFailsWith<IllegalArgumentException> { rows(ordinary to fresh.forGate(rebuilt)) }
            assertFailsWith<IllegalArgumentException> { rows(ordinary to current.forGate(next)) }
            assertNull(current.replaceForLock(film, 1_021_000_000))
            assertNull(fresh.replaceForLock(film, 1_021_000_000))
            assertSame(pending, current.forGate(next))
            val empty = ordinary.observed(skipAt = null, exit = null, exitAt = null, lockAt = null).second
            assertEquals(empty, fresh.forGate(rebuilt))
        }
    }

    @Test fun onlyTheRebuiltListenerCanDeliverAPendingExit() {
        val owner = FilmGate.Host("fixture")
        val gate = checkNotNull(owner.open(film))
        val old = ordinary.bind(owner, gate)
        old.skip(1_000_000_000)
        val pending = checkNotNull(owner.save(gate))
        assertEquals(false, pending.visit.delivered)
        old.retire()

        val restored = FilmGate.Host("fixture", pending)
        val rebuilt = checkNotNull(restored.open(film, interruptions = setOf(FilmInterruption.CALL)))
        val fresh = ordinary.bind(restored, rebuilt)
        assertNull(fresh.takeExit(1_005_000_000))
        rebuilt.interrupt(FilmInterruption.CALL, false)
        // Both gates could navigate. The discarded host still owns its original gate.
        assertNull(old.takeExit(1_009_999_998))
        val queued = fresh.takeExitFrom(old, 1_009_999_999)
        val current = fresh.takeExit(1_010_000_000)
        assertEquals(listOf(null, FilmExit.BEGIN_EPISODE), listOf(queued, current))
        assertNull(fresh.takeExit(1_011_000_000))
        val delivered = checkNotNull(restored.save(rebuilt))
        assertTrue(delivered.visit.delivered)
        fresh.responsiveLock(1_020_000_000)
        assertEquals(second.copy(exit = null, exitAtNs = null, lockAtNs = null), old.forGate(gate))
        assertEquals(second.copy(skipAtNs = null, lockAtNs = null), fresh.forGate(rebuilt))
        assertFailsWith<IllegalArgumentException> { rows(ordinary to fresh.forGate(rebuilt)) }
        fresh.retire()

        val resumed = FilmGate.Host("fixture", delivered)
        val closed = checkNotNull(resumed.open(film))
        assertNull(ordinary.bind(resumed, closed).takeExit(1_021_000_000))
    }

    private fun restorePendingReplay(installed: FilmEdition?) {
        val owner = FilmGate.Host("fixture")
        val automatic = checkNotNull(owner.open(film))
        automatic.skip()
        assertEquals(FilmExit.BEGIN_EPISODE, automatic.takeExit())
        val replay = checkNotNull(owner.open(film, replayRequested = true))
        val old = ordinary.bind(owner, replay)
        old.skip(1_000_000_000)
        val pending = checkNotNull(owner.save(replay))
        assertTrue(pending.visit.replay && !pending.visit.delivered)
        old.retire()

        val restored = FilmGate.Host("fixture", pending)
        assertNull(restored.open(installed, replayRequested = true))
        val rebuilt = checkNotNull(restored.open(installed, interruptions = setOf(FilmInterruption.BACKGROUND)))
        val fresh = ordinary.bind(restored, rebuilt)
        assertNull(fresh.takeExit(1_005_000_000))
        rebuilt.interrupt(FilmInterruption.BACKGROUND, false)
        assertNull(old.takeExit(1_008_000_000))
        assertNull(fresh.takeExitFrom(old, 1_009_000_000))
        assertEquals(FilmExit.RETURN_TO_TITLE, fresh.takeExit(1_010_000_000))
        assertNull(fresh.takeExit(1_011_000_000))
        val delivered = checkNotNull(restored.save(rebuilt))
        assertEquals(installed, delivered.edition)
        assertTrue(delivered.visit.replay && delivered.visit.delivered)
        fresh.responsiveLock(1_020_000_000)
        val title = second.copy(replay = true, exit = Exit.RETURN_TO_TITLE, skipAtNs = null, lockAtNs = null)
        assertEquals(title, fresh.forGate(rebuilt))
        assertEquals(title.copy(skipAtNs = second.skipAtNs, exit = null, exitAtNs = null), old.forGate(replay))
        assertFailsWith<IllegalArgumentException> { rows(ordinary to fresh.forGate(rebuilt)) }
        fresh.retire()

        val resumed = FilmGate.Host("fixture", delivered)
        val closed = checkNotNull(resumed.open(film))
        assertNull(ordinary.bind(resumed, closed).takeExit(1_021_000_000))
    }

    @Test fun pendingReplayReturnsToTitleAfterEditionChange() = restorePendingReplay(film.copy(version = "v2"))

    @Test fun pendingReplayReturnsToTitleAfterFilmRemoval() = restorePendingReplay(null)

    private fun interruptedReplay(installed: FilmEdition, expected: FilmView) {
        val owner = FilmGate.Host("fixture")
        val automatic = checkNotNull(owner.open(film))
        val opening = ordinary.bind(owner, automatic)
        opening.skip(1_000_000_000)
        assertEquals(FilmExit.BEGIN_EPISODE, opening.takeExit(1_010_000_000))
        val replay = checkNotNull(owner.open(film, replayRequested = true))
        val old = ordinary.bind(owner, replay)
        replay.position(6_321)
        val blockers = FilmInterruption.entries.toSet()
        for (reason in blockers) replay.interrupt(reason, true)
        val saved = checkNotNull(owner.save(replay))
        assertEquals(FilmView.InProgress(6_321, true), saved.visit.view)
        old.retire()

        val restored = FilmGate.Host("fixture", saved)
        val gate = checkNotNull(restored.open(installed, interruptions = blockers))
        val fresh = ordinary.bind(restored, gate)
        assertEquals(expected, gate.view)
        gate.interrupt(FilmInterruption.CALL, false)
        fresh.skip(900_000_000)
        assertNull(fresh.takeExit(950_000_000))
        gate.interrupt(FilmInterruption.BACKGROUND, false)
        fresh.skipFrom(old, 999_999_999)
        assertEquals(expected, gate.view)
        val matching = expected is FilmView.InProgress
        assertEquals(if (matching) FilmPhase.OFFER else FilmPhase.CLOSED, gate.phase)
        fresh.skip(1_000_000_000)
        assertNull(fresh.takeExitFrom(old, 1_009_999_999))
        assertEquals(FilmExit.RETURN_TO_TITLE, fresh.takeExit(1_010_000_000))
        assertNull(fresh.takeExit(1_011_000_000))
        val delivered = checkNotNull(restored.save(gate))
        assertEquals(installed, delivered.edition)
        assertTrue(delivered.visit.replay && delivered.visit.delivered)
        fresh.lockFrom(opening, 1_020_000_000)
        fresh.responsiveLock(1_020_000_000)
        val title = fresh.forGate(gate)
        assertEquals(second.copy(replay = true, exit = Exit.RETURN_TO_TITLE,
            skipAtNs = second.skipAtNs.takeIf { matching }, lockAtNs = null), title)
        assertFailsWith<IllegalArgumentException> { rows(ordinary to title) }
        val next = checkNotNull(restored.open(installed, replayRequested = true))
        assertEquals(FilmView.InProgress(0, true), next.view)
    }

    @Test fun changedReplayEditionDiscardsPositionBeforeSkip() =
        interruptedReplay(film.copy(version = "v2"), FilmView.Closed)

    @Test fun matchingReplayEditionOffersSavedPositionBeforeSkip() =
        interruptedReplay(film.copy(), FilmView.InProgress(6_321, true))

    private fun crossedLock(staleFirst: Boolean, currentResponds: Boolean) {
        val retired = FilmGate.Host("fixture")
        val oldGate = checkNotNull(retired.open(film))
        val old = ordinary.bind(retired, oldGate)
        val saved = checkNotNull(retired.save(oldGate))
        old.skip(1_000_000_000)
        old.takeExit(1_010_000_000)
        old.retire()
        val owner = FilmGate.Host("fixture", saved)
        val gate = checkNotNull(owner.open(film))
        val fresh = ordinary.bind(owner, gate)
        fresh.skip(1_000_000_000)
        assertEquals(FilmExit.BEGIN_EPISODE, fresh.takeExit(1_010_000_000))
        assertEquals(old.forGate(oldGate), fresh.forGate(gate))
        if (staleFirst) fresh.lockFrom(old, 1_019_999_999)
        if (currentResponds) fresh.lockFrom(fresh, 1_020_000_000)
        if (!staleFirst) fresh.lockFrom(old, 1_019_999_999)
        val observed = fresh.forGate(gate)
        if (!currentResponds) {
            assertNull(observed.lockAtNs)
            assertFailsWith<IllegalArgumentException> { rows(ordinary.copy(skipToLockNs = 19_999_999) to observed) }
            return
        }
        assertEquals(second, observed)
        val result = rows(ordinary.copy(firstMovingNs = 300_000_001) to observed)
        assertEquals(20L, result.getValue("skipToLockMs").value)
        assertNull(result.getValue("skipToLockMs").withinTarget)
        assertEquals(false, result.getValue("firstFrameMs").withinTarget)
    }

    @Test fun staleLockBeforeTheCurrentResponse() = crossedLock(staleFirst = true, currentResponds = true)

    @Test fun staleLockAfterTheCurrentResponse() = crossedLock(staleFirst = false, currentResponds = true)

    @Test fun staleLockWithoutACurrentResponse() = crossedLock(staleFirst = true, currentResponds = false)

    private enum class Queued { SKIP, EXIT, LOCK }

    private fun queuedEvent(queued: Queued, freshEvent: Boolean, sameGate: Boolean = false) {
        val prior = FilmGate.Host("fixture")
        val oldGate = checkNotNull(prior.open(film))
        val old = ordinary.bind(prior, oldGate)
        var listener = old
        // Queue before teardown. Only the destination changes when the listener is replaced.
        val skip = { listener.skipFrom(old, 1_000_000_001) }
        val exit = { listener.takeExitFrom(old, 1_009_999_999) }
        val lock = { listener.lockFrom(old, 1_019_999_999) }
        val saved = checkNotNull(prior.save(oldGate))
        old.retire()
        val current = if (sameGate) prior else FilmGate.Host("fixture", saved)
        val gate = if (sameGate) oldGate else checkNotNull(current.open(film))
        val fresh = ordinary.bind(current, gate)
        listener = fresh
        old.retire()
        old.skip(1_000_000_000)
        assertTrue(oldGate.canSkip)

        if (queued == Queued.SKIP) skip()
        if (queued != Queued.SKIP || freshEvent) listener.skipFrom(fresh, 1_000_000_000)
        val staleExit = if (queued == Queued.EXIT) exit() else null
        val delivered = if (queued != Queued.EXIT || freshEvent) listener.takeExitFrom(fresh, 1_010_000_000) else null
        if (!sameGate || queued == Queued.LOCK) lock()
        if (queued != Queued.LOCK || freshEvent) listener.lockFrom(fresh, 1_020_000_000)
        val observed = listener.forGate(gate)
        skip()
        assertNull(exit())
        lock()
        assertSame(observed, listener.forGate(gate))
        assertNull(staleExit)
        if (freshEvent) {
            assertEquals(FilmExit.BEGIN_EPISODE, delivered)
            assertEquals(second, observed)
            assertEquals(20L, rows(ordinary to observed).getValue("skipToLockMs").value)
        } else {
            assertEquals(if (queued == Queued.LOCK) FilmExit.BEGIN_EPISODE else null, delivered)
            assertNull(observed.lockAtNs)
            val plausible = ordinary.copy(skipToLockNs = if (queued == Queued.EXIT) 20_000_000 else 19_999_999)
            assertFailsWith<IllegalArgumentException> { rows(plausible to observed) }
            when (queued) {
                Queued.SKIP -> assertTrue(gate.canSkip)
                Queued.EXIT -> assertEquals(FilmExit.BEGIN_EPISODE, gate.takeExit())
                Queued.LOCK -> assertNull(gate.takeExit())
            }
        }
    }

    @Test fun queuedSkipCannotSupplyAMissingSkip() = queuedEvent(Queued.SKIP, freshEvent = false)

    @Test fun queuedExitCannotSupplyAMissingExit() = queuedEvent(Queued.EXIT, freshEvent = false)

    @Test fun queuedSkipCannotDisplaceAFreshSkip() = queuedEvent(Queued.SKIP, freshEvent = true)

    @Test fun queuedExitCannotConsumeAFreshExit() = queuedEvent(Queued.EXIT, freshEvent = true)

    @Test fun sameGateCannotSupplySkip() = queuedEvent(Queued.SKIP, freshEvent = false, sameGate = true)

    @Test fun sameGateCannotSupplyExit() = queuedEvent(Queued.EXIT, freshEvent = false, sameGate = true)

    @Test fun sameGateCannotSupplyLock() = queuedEvent(Queued.LOCK, freshEvent = false, sameGate = true)

    @Test fun sameGateCannotDisplaceSkip() = queuedEvent(Queued.SKIP, freshEvent = true, sameGate = true)

    @Test fun sameGateCannotConsumeExit() = queuedEvent(Queued.EXIT, freshEvent = true, sameGate = true)

    @Test fun sameGateCannotDisplaceLock() = queuedEvent(Queued.LOCK, freshEvent = true, sameGate = true)

    private fun listenerGap(replaceGate: Boolean) {
        val reasons = FilmInterruption.entries
        for (order in listOf(reasons, reasons.reversed())) {
            fun interrupted(run: Run, detach: Boolean): Opening {
                val owner = FilmGate.Host("fixture")
                val original = checkNotNull(owner.open(film))
                val old = run.bind(owner, original)
                val queuedExit = old::takeExit
                old.skip(1_000_000_000)
                val skipped = old.forGate(original)
                for (reason in reasons) original.interrupt(reason, true)
                assertNull(old.takeExit(1_001_000_000))
                assertNull(old.replaceForLock(film, 1_002_000_000))
                if (detach) old.retire()
                val gate = if (detach && replaceGate) {
                    checkNotNull(owner.replaceFilm(original.checkpoint(), film))
                } else original
                gate.interrupt(order.first(), false)
                assertNull(queuedExit(1_005_000_000))
                gate.interrupt(order.last(), false)
                if (detach) {
                    // Nobody is listening when the last blocker clears.
                    assertNull(queuedExit(1_009_999_999))
                    assertEquals(false, gate.checkpoint().delivered)
                }
                val current = if (detach) run.bind(owner, gate) else old
                if (detach) assertNull(current.takeExitFrom(old, 1_009_999_999))
                assertEquals(FilmExit.BEGIN_EPISODE, current.takeExit(1_010_000_000))
                assertNull(current.takeExit(1_011_000_000))
                if (detach) {
                    assertNull(current.replaceForLock(film, 1_015_000_000))
                    current.lockFrom(old, 1_019_999_999)
                    old.responsiveLock(1_020_000_000)
                    assertSame(skipped, old.forGate(original))
                    assertEquals(run.observed(exit = null, exitAt = null, lockAt = null).second, skipped)
                }
                current.responsiveLock(1_020_000_000)
                return current.forGate(gate)
            }
            val a = interrupted(entry, false)
            val b = interrupted(ordinary, false)
            assertEquals(first, a)
            assertEquals(second, b)
            val reports = compare(500, 23L, 12, entry, ordinary, a, b)
            for (report in reports.values) assertEquals(20L, report.rows.getValue("skipToLockMs").value)
            val partialA = interrupted(entry, true)
            val partialB = interrupted(ordinary, true)
            assertEquals(a.copy(skipAtNs = null, lockAtNs = null), partialA)
            assertEquals(b.copy(skipAtNs = null, lockAtNs = null), partialB)
            assertFailsWith<IllegalArgumentException> { compare(500, 23L, 12, entry, ordinary, partialA, b) }
            assertFailsWith<IllegalArgumentException> { compare(500, 23L, 12, entry, ordinary, a, partialB) }
        }
    }

    @Test fun detachedAfterSkipLeavesTheExitForTheNextListener() = listenerGap(replaceGate = false)

    @Test fun detachedAfterSkipLeavesTheExitForTheNextGate() = listenerGap(replaceGate = true)

    @Test fun retiredCallbacksCannotSkipOrDeliverAnExit() {
        val owner = FilmGate.Host("fixture")
        val gate = checkNotNull(owner.open(film))
        val visit = ordinary.bind(owner, gate)
        visit.retire()
        visit.retire()
        visit.skip(1_000_000_000)
        assertTrue(gate.canSkip)
        gate.skip()
        assertNull(visit.takeExit(1_010_000_000))
        assertEquals(FilmExit.BEGIN_EPISODE, gate.takeExit())
        assertNull(visit.forGate(gate).skipAtNs)
        assertNull(visit.forGate(gate).exitAtNs)
    }

    @Test fun equalOffsetsOnAnotherGateCannotSupplyThisOpening() {
        fun capture(): Pair<FilmGate, FilmOpening> {
            val owner = FilmGate.Host("fixture")
            val gate = checkNotNull(owner.open(film))
            assertFailsWith<IllegalArgumentException> { entry.bind(FilmGate.Host("fixture"), gate) }
            return gate to entry.bind(owner, gate).apply {
                skip(1_000_000_000)
                takeExit(1_010_000_000)
                responsiveLock(1_020_000_000)
            }
        }
        val (gate, original) = capture()
        val (otherGate, other) = capture()
        original.retire()
        original.responsiveLock(1_021_000_000)
        assertEquals(original.forGate(gate), other.forGate(otherGate))
        assertFailsWith<IllegalArgumentException> { other.forGate(gate) }
        assertFailsWith<IllegalArgumentException> { original.forGate(otherGate) }
    }

    @Test fun neverBorrowALockFromAReplacementOrASkipFromAnEnd() {
        val owner = FilmGate.Host("fixture")
        val gate = checkNotNull(owner.open(film))
        val visit = ordinary.bind(owner, gate)
        visit.skip(1_000_000_000)
        assertEquals(FilmExit.BEGIN_EPISODE, visit.takeExit(1_010_000_000))
        checkNotNull(owner.open(film, replayRequested = true))
        visit.responsiveLock(1_020_000_000)
        assertNull(visit.forGate(gate).lockAtNs)
        assertFailsWith<IllegalArgumentException> { rows(ordinary to visit.forGate(gate)) }
        for (close in listOf(FilmGate::ended, FilmGate::fileMissing)) {
            val host = FilmGate.Host("fixture")
            val current = checkNotNull(host.open(film))
            val ended = ordinary.bind(host, current)
            close(current)
            ended.skip(1_000_000_000)
            assertEquals(FilmExit.BEGIN_EPISODE, ended.takeExit(1_010_000_000))
            ended.responsiveLock(1_020_000_000)
            val observed = ended.forGate(current)
            assertNull(observed.skipAtNs)
            assertNull(observed.lockAtNs)
            assertFailsWith<IllegalArgumentException> { rows(ordinary to observed) }
        }
    }

    @Test fun responsiveLockCannotSupplyTheMissingExitOrSkip() {
        val gate = checkNotNull(FilmGate.Host("fixture").open(film))
        assertNull(gate.takeExit())
        assertFailsWith<IllegalArgumentException>("A response alone cannot establish an episode exit") {
            rows(ordinary.observed(exit = gate.takeExit()))
        }
        gate.ended()
        val ended = gate.takeExit()
        assertEquals(FilmExit.BEGIN_EPISODE, ended)
        for (bad in listOf(
            ordinary.observed(skipAt = null, exit = ended),
            ordinary.observed(replay = true),
            ordinary.observed(exit = FilmExit.RETURN_TO_TITLE),
            ordinary.observed(exitAt = null),
            ordinary.observed(lockAt = null),
            ordinary.observed(skipAt = 501_999_999, lockAt = 521_999_999),
            ordinary.observed(exitAt = 999_999_999),
            ordinary.observed(exitAt = 1_020_000_001),
            ordinary.observed(lockAt = 1_020_000_001),
            ordinary to second.copy(phone = 9), ordinary to second.copy(run = 9), ordinary to second.copy(build = 9),
        )) assertFailsWith<IllegalArgumentException> { rows(bad) }
        assertFailsWith<IllegalArgumentException> {
            compare(500, 23L, 12, entry, ordinary, first.copy(exit = Exit.RETURN_TO_TITLE), second)
        }
    }

    @Test fun exportRetainsFullSeedEvenWhenRequestsCoincide() {
        val other = 23L + (1L shl 48)
        assertEquals(requests(500, 23L), requests(500, other))
        val original = compare(500, 23L, 12, entry, ordinary, first, second)
        val changed = compare(500, other, 12, entry, ordinary, first, second)
        for (role in original.keys) assertNotEquals(original.getValue(role), changed.getValue(role))
    }

    @Test fun exportRetainsEachOpeningEvenWhenIntervalsCoincide() {
        val original = compare(500, 23L, 12, entry, ordinary, first, second)
        val later = first.copy(skipAtNs = 1_000_000_001, exitAtNs = 1_010_000_001, lockAtNs = 1_020_000_001)
        val changed = compare(500, 23L, 12, entry, ordinary, later, second)
        assertEquals(original.getValue("Everyday"), changed.getValue("Everyday"))
        assertEquals(original.getValue("Entry").rows, changed.getValue("Entry").rows)
        assertNotEquals(original.getValue("Entry"), changed.getValue("Entry"))
    }

    @Test fun limitsAndPlan() {
        val reports = compare(500, 23L, 12, entry, ordinary, first, second)
        val plan = File(System.getProperty("plan")).readText()
        val keys = listOf("firstFrameMs", "seekMs", "stepBackMs", "droppedPerMin", "wrongSeeksOf50")
        for ((name, caps) in mapOf("Entry" to listOf(600L, 300L, 200L), "Everyday" to listOf(300L, 150L, 100L))) {
            val report = reports.getValue(name)
            val limits = caps + listOf(3L, 0L)
            assertEquals(limits, keys.map { report.rows.getValue(it).maximum })
            assertEquals(limits, keys.map { report.rows.getValue(it).value })
            assertTrue(keys.all { report.rows.getValue(it).withinTarget == true })
            assertTrue(report.rows.keys.all { it in plan })
            assertTrue((listOf(report.trace.tier.name) + caps).joinToString(" ") in plan.replace(Regex("\\s+"), " "))
        }
    }

    @Test fun oneOverAndWorstSeek() {
        val slow = ordinary.copy(
            firstMovingNs = 300_000_001, stepNs = 100_000_001, dropped = 4,
            seeks = seeks.dropLast(1) + seeks.last().copy(elapsedNs = 150_000_001),
        )
        val report = rows(slow)
        for (name in listOf("firstFrameMs", "seekMs", "stepBackMs", "droppedPerMin")) {
            assertEquals(false, report.getValue(name).withinTarget)
        }
        assertEquals(151L, report.getValue("seekMs").value)
        assertEquals(9_223_372_036_855L, rows(ordinary.copy(firstMovingNs = Long.MAX_VALUE))["firstFrameMs"]?.value)
    }

    @Test fun failedExactFramesAreNeverFast() {
        val bad = seeks.mapIndexed { i, seek ->
            when (i) {
                0 -> seek.copy(printed = (seek.requested + 1) % 500)
                49 -> seek.copy(printed = null)
                else -> seek
            }
        }.toMutableList()
        val run = ordinary.copy(seeks = bad, stepPrinted = 13)
        val report = compare(500, 23L, 12, entry, run, first, second).getValue("Everyday")
        bad.clear()
        assertEquals(50, report.trace.seeks.size)
        assertEquals(2L, report.rows.getValue("wrongSeeksOf50").value)
        assertEquals(false, report.rows.getValue("wrongSeeksOf50").withinTarget)
        for (key in listOf("seekMs", "stepBackMs")) {
            assertNull(report.rows.getValue(key).value)
            assertNull(report.rows.getValue(key).withinTarget)
        }
    }

    @Test fun pairedRunsWithholdOnlyTheTimingThatMissedItsFrame() {
        val floor = entry.copy(
            seeks = entry.seeks.dropLast(1) + entry.seeks.last().copy(printed = null),
            stepNs = 200_000_001,
        )
        val reference = ordinary.copy(
            seeks = seeks.dropLast(1) + seeks.last().copy(elapsedNs = 150_000_001),
            stepPrinted = null,
        )
        val reports = compare(500, 23L, 12, floor, reference, first, second)
        val keys = listOf("seekMs", "stepBackMs", "wrongSeeksOf50")
        val a = keys.map { reports.getValue("Entry").rows.getValue(it) }
        val b = keys.map { reports.getValue("Everyday").rows.getValue(it) }
        assertEquals(listOf(null, 201L, 1L), a.map { it.value })
        assertEquals(listOf(151L, null, 0L), b.map { it.value })
        assertEquals(listOf(300L, 200L, 0L), a.map { it.maximum })
        assertEquals(listOf(150L, 100L, 0L), b.map { it.maximum })
        assertEquals(listOf(null, false, false), a.map { it.withinTarget })
        assertEquals(listOf(false, null, true), b.map { it.withinTarget })
    }

    @Test fun unsupportedTiersKeepUnscoredTimes() {
        for (tier in listOf(Tier.Lite, Tier.Mid)) {
            val report = rows(ordinary.copy(tier = tier))
            for (name in listOf("firstFrameMs", "seekMs", "stepBackMs")) {
                assertNull(report.getValue(name).withinTarget)
                assertTrue(report.getValue(name).value!! > 0)
            }
            assertEquals(true, report.getValue("wrongSeeksOf50").withinTarget)
            assertEquals(true, report.getValue("droppedPerMin").withinTarget)
        }
    }

    @Test fun rawDeltasAndUnbudgetedTimings() {
        val report = rows(ordinary)
        assertEquals(11, report.size)
        val expected = mapOf(
            "openDeltaKiB" to 400L, "closedDeltaKiB" to -2L, "chargeDropPermille" to 8L,
            "peakRiseDeciC" to 32L, "coldToFilmMs" to 502L, "skipToLockMs" to 20L,
        )
        expected.forEach { (key, value) ->
            assertEquals(value, report.getValue(key).value)
            assertNull(report.getValue(key).withinTarget)
        }
    }

    @Test fun seededRequestsAndWholeSample() {
        assertEquals((0..49).toSet(), requests(50, 9L).toSet())
        assertEquals(50, requests(500, 23L).distinct().size)
        assertTrue(requests(500, 23L) != requests(500, 24L))
        for (bad in listOf(49, 90_001, Int.MAX_VALUE)) {
            assertFailsWith<IllegalArgumentException> { requests(bad, 0L) }
        }
        for (bad in listOf(seeks.drop(1), seeks + seeks.first(), seeks.reversed(), List(50) { seeks.first() })) {
            assertFailsWith<IllegalArgumentException> { rows(ordinary.copy(seeks = bad)) }
        }
    }

    @Test fun invalidContextsAndIntervals() {
        for (bad in listOf(
            ordinary.copy(phone = 1), ordinary.copy(run = 11), ordinary.copy(build = 2),
            ordinary.copy(firstMovingNs = 0), ordinary.copy(stepNs = -1), ordinary.copy(stepFrom = 12),
            ordinary.copy(seeks = seeks.dropLast(1) + seeks.last().copy(elapsedNs = 0)),
            ordinary.copy(playbackSeconds = 59), ordinary.copy(dropped = -1), ordinary.copy(openPssKiB = 0),
            ordinary.copy(playAndStepSeconds = 601), ordinary.copy(endChargePermille = 851),
            ordinary.copy(startChargePermille = 1001), ordinary.copy(peakDeciC = 259),
            ordinary.copy(coldToFilmNs = -1), ordinary.copy(skipToLockNs = 0),
        )) assertFailsWith<IllegalArgumentException> { rows(bad) }
        assertFailsWith<IllegalArgumentException> { compare(500, 23L, 499, entry, ordinary, first, second) }
    }
}
