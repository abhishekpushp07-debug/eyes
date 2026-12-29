package studio.engine

import org.junit.Assert.*
import org.junit.Test
import studio.engine.session.EpisodeHandover
import studio.engine.session.SeasonFlow
import studio.engine.session.SeasonFlow.Active
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Finish
import studio.engine.session.SeasonFlow.Pack
import studio.engine.session.SeasonFlow.Stored
import studio.engine.session.handover
import studio.engine.vm.Journal
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonFacts
import studio.engine.world.SeasonRoster
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.SeasonId
import studio.kernel.TitleId

private val origin = EpisodeKey(TitleId("sample"), SeasonId("trial"), 1)
private val successor = origin.copy(episode = 2)
private val boundaryFacts =
    checkNotNull(SeasonFacts.start(SeasonRoster(emptySet(), emptyMap(), emptySet())).getOrNull())
private val completed = Stored(origin, EpisodeResult(Carry(FlagId("FOUND"), -3), 120, 712), boundaryFacts)

private class Boundary(selection: Long = 91, revision: Long = 6) {
    var saved = Checkpoint(selection, revision, Active(origin, Journal(3)), emptyList())
    var availability = Pack.Ready
    var writes = 0

    fun restore(count: Int = 2) = SeasonFlow(saved, count, {
        check(saved.between)
        availability
    }, { World(it.key, it.carry, it.facts) }) { old, next ->
        check(old === saved)
        saved = next
        writes++
    }

    fun finish(): EpisodeHandover {
        val writer = restore()
        writer.finish(Finish(saved, completed))
        return writer.handover()
    }
}

// Test-only producer. A separately compiled caller can receive these values without engine friend access.
public fun syntheticHandovers(): List<EpisodeHandover> {
    val boundary = Boundary()
    val ready = boundary.finish()
    val restored = boundary.restore()
    boundary.availability = Pack.Missing
    val missing = restored.handover()
    boundary.availability = Pack.TooNew
    val tooNew = restored.handover()
    val complete = boundary.restore(1).handover()
    return listOf(ready, missing, tooNew, complete)
}

internal class EpisodeHandoverTest {
    @Test fun finishAndRestoreExposeOnlyTheSameNextKeyWithoutAnotherWrite() {
        val session = Boundary()
        val view = session.finish()
        val saved = session.saved
        assertTrue(saved.between)
        assertEquals(EpisodeHandover.Available(successor), view)
        assertEquals(view, session.restore().handover())
        assertSame(saved, session.saved)
        assertSame(completed, saved.results.single())
        assertEquals(1, session.writes)
    }

    @Test fun everyStopHasItsOwnPublicValue() {
        assertEquals(listOf(
            EpisodeHandover.Available(successor),
            EpisodeHandover.PackMissing(successor),
            EpisodeHandover.EngineTooOld,
            EpisodeHandover.SeasonComplete,
        ), syntheticHandovers())
    }

    @Test fun staleReadyKeyCannotStartAfterRemovalAndReinstallStartsOnce() {
        val session = Boundary()
        val earlier = session.finish() as EpisodeHandover.Available
        val saved = session.saved
        val restored = session.restore()
        session.availability = Pack.Missing
        assertNull(restored.start(earlier.key))
        assertEquals(EpisodeHandover.PackMissing(successor), restored.handover())
        session.availability = Pack.TooNew
        assertNull(restored.start(earlier.key))
        assertSame(EpisodeHandover.EngineTooOld, restored.handover())
        assertSame(saved, session.saved)
        session.availability = Pack.Ready
        val fresh = restored.handover() as EpisodeHandover.Available
        assertEquals(World(successor, completed.result.carry, boundaryFacts), restored.start(fresh.key))
        assertNull(restored.start(fresh.key))
        assertEquals(2, session.writes)
    }

    @Test fun ownerRejectsIdenticalKeysFromAnotherSelectionRevisionOrRestoredSnapshot() {
        val selected = Boundary()
        val shown = selected.finish() as EpisodeHandover.Available
        val observed = selected.saved

        fun startIfCurrent(session: Boundary): World? {
            val writer = session.restore()
            if (writer.checkpoint !== observed || !writer.checkpoint.between) return null
            if (writer.handover() != shown) return null
            return writer.start(shown.key)
        }

        for (replacement in listOf(Boundary(selection = 92), Boundary(revision = 7), Boundary())) {
            assertEquals(shown, replacement.finish())
            assertNull(startIfCurrent(replacement))
            assertEquals(1, replacement.writes)
        }
        assertEquals(successor, startIfCurrent(selected)?.episode)
        assertNull(startIfCurrent(selected))
        assertEquals(2, selected.writes)
    }

    @Test fun missingOnFinishAndRestoreReturnsTheExactLookedUpKey() {
        val session = Boundary()
        session.availability = Pack.Missing
        val missing = session.finish()
        assertEquals(EpisodeHandover.PackMissing(successor), missing)
        assertEquals(missing, session.restore().handover())
        assertEquals(1, session.writes)

        val first = EpisodeKey(TitleId("another"), SeasonId("season-two"), 1)
        val rows = (1..4).map { completed.copy(key = first.copy(episode = it)) }
        val saved = Checkpoint(21, 87, null, rows)
        val requests = mutableListOf<EpisodeKey>()
        val writer = SeasonFlow(saved, 6, {
            requests.add(it)
            Pack.Missing
        }, { error("unexpected opening") }, { _, _ -> error("unexpected write") })
        val target = (writer.handover() as EpisodeHandover.PackMissing).key
        assertEquals(first.copy(episode = 5), target)
        assertEquals(listOf(target), requests)
        assertSame(saved, writer.checkpoint)
    }

    @Test fun activeOrUncertainWriterCannotIssueATargetUntilRestored() {
        val active = Boundary().saved
        var durable = active
        val writer = SeasonFlow(active, 2, { error("lookup before confirmed commit") },
            { error("unexpected opening") }) { _, update ->
            durable = update
            throw java.io.IOException("lost commit acknowledgement")
        }
        assertThrows(IllegalStateException::class.java) { writer.handover() }
        assertThrows(java.io.IOException::class.java) { writer.finish(Finish(active, completed)) }
        assertThrows(IllegalStateException::class.java) { writer.handover() }
        val restored = SeasonFlow(durable, 2, { Pack.Missing }, { error("unexpected opening") },
            { _, _ -> error("unexpected write") })
        assertEquals(EpisodeHandover.PackMissing(successor), restored.handover())
    }

    @Test fun lookupCannotReenterTheWriterToIssueASecondDecision() {
        val session = Boundary()
        session.finish()
        lateinit var writer: SeasonFlow
        writer = SeasonFlow(session.saved, 2, {
            assertThrows(IllegalStateException::class.java) { writer.handover() }
            Pack.Missing
        }, { error("unexpected opening") }, { _, _ -> error("unexpected write") })
        assertEquals(EpisodeHandover.PackMissing(successor), writer.handover())
    }
}
