package studio.app

import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.app.film.FilmEdition
import studio.app.film.FilmExit
import studio.app.film.FilmSave
import studio.app.film.FilmGate
import studio.app.film.FilmInterruption
import studio.app.film.FilmPhase
import studio.app.film.FilmView
import studio.app.film.FilmVisit

class FilmGateTest {
    private fun opening() = FilmGate(FilmView.New, 120_000)

    private val film = FilmEdition("v1", "intro", "speech", "description", 120_000)

    private fun reopen(visit: FilmVisit, version: String = "v1", duration: Long? = 120_000): FilmGate {
        val saved = FilmSave("a", film.copy(), visit.copy())
        return checkNotNull(FilmGate.Host("a", saved).open(duration?.let { film.copy(version, durationMs = it) }))
    }

    private fun savedReplay(): FilmGate {
        val first = FilmGate.Host(FilmView.New)
        val opening = checkNotNull(first.begin(120_000))
        opening.skip()
        assertEquals(FilmExit.BEGIN_EPISODE, opening.takeExit())
        return checkNotNull(first.begin(120_000, replayRequested = true)).apply { position(54_321) }
    }

    @Test fun savedReplayOffersItsOwnPositionAndExit() {
        val gate = reopen(savedReplay().checkpoint())
        assertEquals(FilmPhase.OFFER, gate.phase)
        assertEquals(FilmView.InProgress(54_321, true), gate.view)
        gate.resume()
        assertEquals(FilmPhase.PLAYING, gate.phase)
        gate.back()
        assertEquals(FilmExit.RETURN_TO_TITLE, gate.takeExit())
    }

    @Test fun savedReplayClosedBeforeNavigationKeepsItsPendingExit() {
        val replay = savedReplay()
        replay.skip()
        val gate = reopen(replay.checkpoint(), duration = null)
        assertEquals(FilmExit.RETURN_TO_TITLE, gate.takeExit())
        assertNull(gate.takeExit())
    }

    @Test fun deliveredVisitsStayDeliveredWhenReopened() {
        for (gate in listOf(opening(), savedReplay())) {
            gate.ended()
            checkNotNull(gate.takeExit())
            assertNull(reopen(gate.checkpoint()).takeExit())
        }
    }

    @Test fun changedEditionDoesNotResumeAnOldPosition() {
        val replay = savedReplay()
        for (duration in listOf(120_000L, 1_000L)) {
            val gate = reopen(replay.checkpoint(), "v2", duration)
            assertEquals(FilmPhase.CLOSED, gate.phase)
            assertFalse(gate.canSkip || gate.wordsOn)
            assertEquals(FilmExit.RETURN_TO_TITLE, gate.takeExit())
            assertNull(gate.takeExit())
        }
    }

    @Test fun freshOwnerResumesASavedReplayAfterBothInterruptionsClear() {
        val original = FilmGate.Host("a")
        assertNull(original.open(film, replayRequested = true))
        val first = checkNotNull(original.open(film))
        first.skip()
        assertEquals(FilmExit.BEGIN_EPISODE, first.takeExit())
        val replay = checkNotNull(original.open(film, replayRequested = true))
        assertNull(original.save(first))
        replay.position(119_999)
        val saved = checkNotNull(original.save(replay))
        val fresh = FilmGate.Host("a", saved.copy(visit = saved.visit.copy(), edition = film.copy()))
        assertNull(fresh.open(film, replayRequested = true))
        val next = checkNotNull(fresh.open(film.copy(), interruptions = FilmInterruption.entries.toSet()))
        next.interrupt(FilmInterruption.BACKGROUND, false)
        next.resume()
        assertEquals(FilmPhase.INTERRUPTED, next.phase)
        next.interrupt(FilmInterruption.CALL, false)
        assertEquals(FilmPhase.OFFER, next.phase)
        assertEquals(FilmView.InProgress(119_999, true), next.view)
        next.resume()
        next.ended()
        val pending = checkNotNull(fresh.save(next))
        val owner = FilmGate.Host("a", pending)
        assertNull(owner.open(film, replayRequested = true))
        val closed = checkNotNull(owner.open(null))
        assertEquals(FilmExit.RETURN_TO_TITLE, closed.takeExit())
        assertNull(owner.open(film))
        val delivered = checkNotNull(owner.save(closed))
        assertNull(checkNotNull(FilmGate.Host("a", delivered).open(film)).takeExit())
        val explicit = checkNotNull(FilmGate.Host("a", delivered).open(film, replayRequested = true))
        assertEquals(FilmView.InProgress(0, true), explicit.view)
    }

    @Test fun onlyTheExactTitleAndEditionCanResume() {
        for (replay in listOf(false, true)) {
            val saved = FilmSave("a", film, FilmVisit(FilmView.InProgress(500, replay), replay, false))
            assertNull(FilmGate.Host("b", saved).open(film))
            val expected = if (replay) FilmExit.RETURN_TO_TITLE else FilmExit.BEGIN_EPISODE
            for (other in listOf(null, film.copy(version = "v2"), film.copy(asset = "other"),
                film.copy(words = "other"), film.copy(seen = "other"), film.copy(durationMs = 119_999))) {
                val owner = FilmGate.Host("a", saved)
                val gate = checkNotNull(owner.open(other, interruptions = setOf(FilmInterruption.CALL)))
                gate.resume()
                assertEquals(FilmPhase.CLOSED, gate.phase)
                assertNull(gate.takeExit())
                gate.interrupt(FilmInterruption.CALL, false)
                assertEquals(expected, gate.takeExit())
                assertNull(gate.takeExit())
                val again = FilmGate.Host("a", checkNotNull(owner.save(gate)))
                assertNull(checkNotNull(again.open(film)).takeExit())
            }
        }
    }

    @Test fun replacementCannotRelabelAnOldGateOrBypassTheEditionCheck() {
        val owner = FilmGate.Host("a")
        assertNull(owner.begin(120_000))
        val gate = checkNotNull(owner.open(film))
        gate.position(9_000)
        val first = gate.checkpoint()
        assertNull(owner.restore(first, 120_000))
        assertNull(owner.replaceFilm(first.copy(), film))
        val resumed = checkNotNull(owner.replaceFilm(first, film.copy()))
        assertEquals(FilmPhase.OFFER, resumed.phase)
        assertNull(owner.save(gate))
        val checkpoint = resumed.checkpoint()
        lateinit var replacement: FilmGate
        val v2 = film.copy(version = "v2")
        assertNull(owner.replaceFilm(checkpoint, film, onRead {
            replacement = checkNotNull(owner.replaceFilm(checkpoint, v2))
        }))
        assertNull(owner.save(resumed))
        assertEquals(v2, checkNotNull(owner.save(replacement)).edition)
        assertEquals(FilmPhase.CLOSED, replacement.phase)
        assertNull(resumed.takeExit())
        assertEquals(FilmExit.BEGIN_EPISODE, replacement.takeExit())
        val replay = checkNotNull(owner.open(v2, replayRequested = true))
        assertEquals(FilmView.InProgress(0, true), replay.view)
        assertEquals(v2, checkNotNull(owner.save(replay)).edition)
    }

    private fun onRead(action: () -> Unit) = object : AbstractSet<FilmInterruption>() {
        override val size = 1
        override fun iterator(): Iterator<FilmInterruption> {
            action()
            return setOf(FilmInterruption.CALL).iterator()
        }
    }

    @Test fun replayCannotReplaceTheFirstEpisodeExit() {
        for (saved in listOf(FilmView.New, FilmView.InProgress(500, false))) {
            val owner = FilmGate.Host(saved)
            assertNull(owner.begin(120_000, replayRequested = true))
            val first = checkNotNull(owner.begin(120_000))
            first.skip()
            assertEquals(FilmExit.BEGIN_EPISODE, first.takeExit())
            val replay = checkNotNull(owner.begin(120_000, replayRequested = true))
            replay.back()
            assertEquals(FilmExit.RETURN_TO_TITLE, replay.takeExit())
        }
    }

    @Test fun readingInterruptionsCannotReplaceANewerVisit() {
        val owner = FilmGate.Host(FilmView.New)
        lateinit var first: FilmGate
        assertNull(owner.begin(120_000, interruptions = onRead { first = checkNotNull(owner.begin(120_000)) }))
        assertEquals(FilmPhase.PLAYING, first.phase)
        val saved = first.checkpoint()
        lateinit var next: FilmGate
        assertNull(owner.restore(saved, 120_000, onRead { next = checkNotNull(owner.restore(saved, 120_000)) }))
        assertEquals(FilmPhase.OFFER, next.phase)
        next.skip()
        assertEquals(FilmExit.BEGIN_EPISODE, next.takeExit())
        assertNull(first.takeExit())
    }

    @Test fun readingInterruptionsCannotRedeliverAnExit() {
        for (replay in listOf(false, true)) {
            val owner = FilmGate.Host(if (replay) FilmView.Closed else FilmView.New)
            val gate = checkNotNull(owner.begin(120_000, replay))
            gate.skip()
            val expected = if (replay) FilmExit.RETURN_TO_TITLE else FilmExit.BEGIN_EPISODE
            val signals = onRead { assertEquals(expected, gate.takeExit()) }
            val replacement = owner.restore(gate.checkpoint(), 120_000, signals)
            replacement?.interrupt(FilmInterruption.CALL, false)
            assertNull(replacement?.takeExit())
            assertNull(replacement)
            assertNull(gate.takeExit())
        }
    }

    @Test fun replacingAVisitRetiresItsCallbacksAndPreventsDuplicateExit() {
        for (replay in listOf(false, true)) {
            val owner = FilmGate.Host(if (replay) FilmView.Closed else FilmView.New)
            val old = checkNotNull(owner.begin(120_000, replay))
            old.position(5_000)
            val saved = old.checkpoint()
            assertNull(owner.begin(120_000))
            val current = checkNotNull(owner.restore(saved, 120_000))
            assertNull(owner.restore(saved, 120_000))
            current.resume()
            old.position(10_000)
            old.ended()
            old.back()
            old.fileMissing()
            assertFalse(old.canSkip || old.wordsOn)
            assertNull(old.takeExit())
            assertNull(owner.restore(old.checkpoint(), null))
            assertEquals(FilmPhase.PLAYING, current.phase)
            assertEquals(FilmView.InProgress(5_000, replay), current.view)
            current.skip()
            assertNull(owner.begin(120_000, replayRequested = true))
            val pending = current.checkpoint()
            val expected = if (replay) FilmExit.RETURN_TO_TITLE else FilmExit.BEGIN_EPISODE
            assertEquals(expected, current.takeExit())
            assertNull(owner.restore(pending, null))
            assertNull(current.takeExit())
            val delivered = current.checkpoint()
            val resumed = checkNotNull(owner.restore(delivered, 120_000))
            assertNull(resumed.takeExit())
            val next = checkNotNull(owner.begin(120_000, replayRequested = true))
            assertNull(owner.restore(resumed.checkpoint(), null))
            next.ended()
            assertEquals(FilmExit.RETURN_TO_TITLE, next.takeExit())
        }
    }

    @Test fun onlyTheLatestUnchangedCheckpointForThisTitleCanRestore() {
        val owner = FilmGate.Host(FilmView.New)
        val gate = checkNotNull(owner.begin(120_000))
        val other = checkNotNull(FilmGate.Host(FilmView.New).begin(120_000))
        val older = gate.checkpoint()
        val current = gate.checkpoint()
        assertEquals(older, current)
        assertNull(owner.restore(older, null))
        assertNull(owner.restore(current.copy(), null))
        assertNull(owner.restore(other.checkpoint(), null))
        gate.position(100)
        assertNull(owner.restore(current, null))
        val beforeCall = gate.checkpoint()
        gate.interrupt(FilmInterruption.CALL, true)
        assertNull(owner.restore(beforeCall, null))
        val paused = checkNotNull(owner.restore(gate.checkpoint(), 120_000))
        assertEquals(FilmPhase.INTERRUPTED, paused.phase)
        paused.interrupt(FilmInterruption.CALL, false)
        val offer = paused.checkpoint()
        paused.resume()
        assertNull(owner.restore(offer, null))
        val resumed = checkNotNull(owner.restore(paused.checkpoint(), 120_000))
        assertEquals(FilmPhase.OFFER, resumed.phase)
        assertEquals(FilmView.InProgress(100, false), resumed.view)
    }

    @Test fun pendingExitTransfersOnlyOnceEvenWhenTheFilmHasGone() {
        val owner = FilmGate.Host(FilmView.Closed)
        val old = checkNotNull(owner.begin(120_000, replayRequested = true))
        old.ended()
        val pending = old.checkpoint()
        val restored = checkNotNull(owner.restore(pending, null, FilmInterruption.entries.toSet()))
        assertNull(old.takeExit())
        assertNull(owner.restore(pending, null))
        old.interrupt(FilmInterruption.CALL, false)
        restored.interrupt(FilmInterruption.BACKGROUND, false)
        assertNull(restored.takeExit())
        restored.interrupt(FilmInterruption.CALL, false)
        assertEquals(FilmExit.RETURN_TO_TITLE, restored.takeExit())
        assertNull(restored.takeExit())
        val next = checkNotNull(owner.begin(120_000))
        assertEquals(FilmPhase.CLOSED, next.phase)
        assertEquals(FilmExit.BEGIN_EPISODE, next.takeExit())
    }

    @Test fun closedVisitRestoresItsOwnExitBeforeAndAfterDelivery() {
        for (replay in listOf(false, true)) {
            val gate = if (replay) FilmGate(FilmView.Closed, 120_000, replayRequested = true) else opening()
            gate.position(5000)
            val resumed = FilmGate(gate.checkpoint(), 120_000)
            assertEquals(FilmPhase.OFFER, resumed.phase)
            resumed.skip()
            val pending = resumed.checkpoint()
            assertEquals(FilmVisit(FilmView.Closed, replay, false), pending)
            val restored = FilmGate(pending, null, setOf(FilmInterruption.BACKGROUND))
            assertEquals(FilmPhase.CLOSED, restored.phase)
            assertNull(restored.takeExit())
            restored.interrupt(FilmInterruption.BACKGROUND, false)
            val expected = if (replay) FilmExit.RETURN_TO_TITLE else FilmExit.BEGIN_EPISODE
            assertEquals(expected, restored.takeExit())
            assertNull(FilmGate(restored.checkpoint(), 120_000).takeExit())
            assertEquals(FilmExit.BEGIN_EPISODE, FilmGate(restored.view, 120_000).takeExit())
            assertEquals(FilmPhase.PLAYING, FilmGate(restored.view, 120_000, replayRequested = true).phase)
        }
    }

    @Test fun inconsistentVisitSnapshotsAreRejected() {
        val playing = FilmView.InProgress(100, true)
        for (snapshot in listOf({ FilmVisit(FilmView.New, false, false) },
            { FilmVisit(playing, false, false) }, { FilmVisit(playing, true, true) })) {
            assertTrue(runCatching(snapshot).exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test fun oneSyntheticEpisodeEntryAtEveryExitTime() {
        // A tiny consumer records only the gate's actual outputs, including any duplicate callbacks.
        val runs = listOf(1_000L, 60_000L, 119_000L, null).map { skipAt ->
            val gate = opening()
            val journal = mutableListOf<Byte>()
            var world = 0
            fun poll() {
                when (gate.takeExit()) {
                    FilmExit.BEGIN_EPISODE -> {
                        journal.add(1)
                        world++
                    }
                    FilmExit.RETURN_TO_TITLE -> error("unexpected replay")
                    null -> Unit
                }
            }
            poll()
            assertTrue(journal.isEmpty())
            gate.position(skipAt ?: 119_999)
            if (skipAt == null) gate.ended() else gate.skip()
            poll()
            assertEquals(1, world)
            gate.ended()
            gate.back()
            poll()
            val hash = MessageDigest.getInstance("SHA-256").digest(world.toString().toByteArray())
            journal.toByteArray() to hash
        }
        for ((journal, hash) in runs) {
            assertArrayEquals(byteArrayOf(1), journal)
            assertArrayEquals(runs.first().second, hash)
        }
    }

    @Test fun backAndSkipAreOnePressFromTheFirstFrame() {
        for (finish in listOf(FilmGate::skip, FilmGate::back)) {
            val gate = opening()
            assertTrue(gate.canSkip && gate.wordsOn)
            assertEquals(FilmView.InProgress(0, false), gate.view)
            finish(gate)
            assertEquals(FilmView.Closed, gate.view)
            assertFalse(gate.canSkip || gate.wordsOn)
            assertEquals(FilmExit.BEGIN_EPISODE, gate.takeExit())
            assertNull(gate.takeExit())
        }
    }

    @Test fun restoredPlaybackOnlyResumesOnRequest() {
        val gate = opening()
        gate.position(54_321)
        gate.position(0)
        gate.position(Long.MAX_VALUE)
        val saved = gate.view
        assertEquals(FilmView.InProgress(54_321, false), saved)
        val restored = FilmGate(saved, 120_000)
        assertEquals(FilmPhase.OFFER, restored.phase)
        assertTrue(restored.canSkip && restored.wordsOn)
        restored.ended()
        assertNull(restored.takeExit())
        restored.resume()
        assertEquals(FilmPhase.PLAYING, restored.phase)
        assertEquals(saved, restored.view)
        val alternate = FilmGate(saved, 120_000)
        alternate.skip()
        assertEquals(FilmExit.BEGIN_EPISODE, alternate.takeExit())
    }

    @Test fun overlappingInterruptionsNeedBothClearAndAChoice() {
        for (first in FilmInterruption.entries) {
            val second = FilmInterruption.entries.single { it != first }
            val gate = opening()
            gate.position(1234)
            gate.interrupt(first, true)
            gate.interrupt(second, true)
            gate.interrupt(first, false)
            gate.interrupt(first, false)
            gate.resume()
            gate.skip()
            gate.ended()
            gate.position(4321)
            assertEquals(FilmPhase.INTERRUPTED, gate.phase)
            assertFalse(gate.canSkip)
            assertNull(gate.takeExit())
            gate.interrupt(second, false)
            assertEquals(FilmPhase.OFFER, gate.phase)
            assertEquals(FilmView.InProgress(1234, false), gate.view)
            gate.resume()
            assertEquals(FilmPhase.PLAYING, gate.phase)
        }
    }

    @Test fun explicitReplayReturnsToTitleEvenAfterKill() {
        val gate = opening()
        gate.ended()
        val next = FilmGate(gate.view, 120_000)
        assertEquals(FilmPhase.CLOSED, next.phase)
        assertEquals(FilmExit.BEGIN_EPISODE, next.takeExit())
        val replay = FilmGate(gate.view, 120_000, replayRequested = true)
        assertEquals(FilmPhase.PLAYING, replay.phase)
        replay.position(5_000)
        val restored = FilmGate(replay.view, 120_000)
        assertEquals(FilmPhase.OFFER, restored.phase)
        restored.back()
        assertEquals(FilmExit.RETURN_TO_TITLE, restored.takeExit())
        assertNull(restored.takeExit())
    }

    @Test fun missingOrInvalidFileNeverBlocksOrRetriesAutomatically() {
        for (length in listOf(null, 0L, -1L, 120_001L, Long.MAX_VALUE)) {
            val gate = FilmGate(FilmView.New, length)
            assertEquals(FilmExit.BEGIN_EPISODE, gate.takeExit())
            assertEquals(FilmPhase.CLOSED, FilmGate(gate.view, 1_000).phase)
            assertEquals(FilmExit.RETURN_TO_TITLE, FilmGate(gate.view, length, replayRequested = true).takeExit())
        }
    }

    @Test fun lossDuringACallDefersNavigationUntilForeground() {
        val gate = FilmGate(FilmView.New, 1000, interruptions = FilmInterruption.entries.toSet())
        assertEquals(FilmPhase.INTERRUPTED, gate.phase)
        gate.fileMissing()
        gate.interrupt(FilmInterruption.CALL, false)
        assertNull(gate.takeExit())
        gate.interrupt(FilmInterruption.BACKGROUND, false)
        assertEquals(FilmExit.BEGIN_EPISODE, gate.takeExit())
        gate.fileMissing()
        assertNull(gate.takeExit())
    }

    @Test fun restoredPositionIsAlwaysInsideTheCurrentFile() {
        for ((position, expected) in listOf(-1L to 0L, 999L to 999L, Long.MAX_VALUE to 999L)) {
            val gate = FilmGate(FilmView.InProgress(position, false), 1000)
            assertEquals(FilmView.InProgress(expected, false), gate.view)
            assertEquals(FilmPhase.OFFER, gate.phase)
        }
    }
}
