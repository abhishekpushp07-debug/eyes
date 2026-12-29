package studio.engine

import java.io.IOException
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.session.Next
import studio.engine.session.NoNextReason
import studio.engine.session.SeasonFlow
import studio.engine.session.SeasonFlow.Active
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Finish
import studio.engine.session.SeasonFlow.Pack
import studio.engine.session.SeasonFlow.Stored
import studio.engine.vm.Journal
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonChange
import studio.engine.world.SeasonFacts
import studio.engine.world.SeasonRoster
import studio.engine.world.SeasonRow
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.kernel.TitleId

internal val first = EpisodeKey(TitleId("sample"), SeasonId("one"), 1)
internal val second = first.copy(episode = 2)
internal val group = ThreadId("group")
internal val person = ContactId("person")
internal val roster = SeasonRoster(setOf(person), mapOf(group to listOf(person)), setOf(group))

internal fun facts(present: Boolean, status: String, name: String): SeasonFacts {
    val origin = checkNotNull(SeasonFacts.start(roster).getOrNull())
    val rows = listOf(
        SeasonRow(1, group, SeasonChange.Removed(person)),
        SeasonRow(2, group, SeasonChange.Presence(person, status)),
        SeasonRow(3, group, SeasonChange.Named(person, name)),
    )
    val visible = if (present) setOf(2, 3) else setOf(1, 2, 3)
    return checkNotNull(origin.afterEpisode(roster, rows, visible).getOrNull())
}

internal val finished = Stored(
    first, EpisodeResult(Carry(FlagId("FOUND"), -3), 120, 712), facts(false, "p1", "n1")
)
internal val next = Next.Episode(second, finished.result.carry, finished.facts)
internal fun fresh() = Checkpoint(23, 11, Active(first, Journal(5)), emptyList())
internal fun open(episode: Next.Episode) = World(episode.key, episode.carry, episode.facts)

private class Slot(var save: Checkpoint = fresh()) {
    var availability = Pack.Ready
    var writes = 0

    fun flow(build: (Next.Episode) -> World = ::open) = SeasonFlow(save, 2, { availability }, build) { old, new ->
        check(save === old)
        save = new
        writes++
    }
}

internal class SeasonFlowTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun finishCommitsCompactHistoryBeforeConsultingTheNextPack() {
        val original = fresh()
        var committed: Checkpoint? = null
        val flow = SeasonFlow(original, 2, {
            assertEquals(second, it)
            assertEquals(listOf(finished), committed?.results)
            assertNull(committed?.current)
            Pack.Ready
        }, ::open) { old, new ->
            assertSame(original, old)
            assertEquals(5, old.current?.journal?.events)
            committed = new
        }
        assertEquals(next, flow.finish(Finish(original, finished)))
        assertSame(committed, flow.checkpoint)
        assertTrue(flow.checkpoint.between)
        assertEquals(12L, flow.checkpoint.revision)
    }

    @Test fun missingAndTooNewPacksPreserveCarryFactsAndOriginalResultAcrossRetries() {
        val slot = Slot()
        slot.availability = Pack.Missing
        val flow = slot.flow()
        assertEquals(Next.None(NoNextReason.PackMissing), flow.finish(Finish(slot.save, finished)))
        val saved = slot.save
        assertNull(flow.start(second))
        slot.availability = Pack.TooNew
        assertEquals(Next.None(NoNextReason.EngineTooOld), flow.next())
        assertNull(flow.start(second))
        assertSame(saved, slot.save)
        assertEquals(1, slot.writes)
        slot.availability = Pack.Ready
        assertEquals(open(next), slot.flow().start(second))
        assertEquals(listOf(finished), slot.save.results)
        assertEquals(Journal(), slot.save.current?.journal)
    }

    @Test fun completionDoesNotAskForAnUnwrittenPackOrDropEarlierResults() {
        val slot = Slot()
        val flow = slot.flow()
        flow.finish(Finish(slot.save, finished))
        assertNotNull(flow.start(second))
        val last = Stored(second, EpisodeResult(Carry(FlagId("FINAL"), 0), 42, 87), facts(true, "p2", "n2"))
        val end = SeasonFlow(slot.save, 2, { error("no third pack") }, ::open) { _, new -> slot.save = new }
        assertEquals(Next.None(NoNextReason.SeasonComplete), end.finish(Finish(slot.save, last)))
        assertEquals(listOf(finished, last), slot.save.results)
        assertTrue(slot.save.between)
        assertEquals(Next.None(NoNextReason.SeasonComplete), end.next())
        assertNull(end.start(first))
    }

    @Test fun startRechecksAvailabilityAndWillNotReplayOrSkipAnEpisode() {
        val slot = Slot()
        val flow = slot.flow()
        assertEquals(next, flow.finish(Finish(slot.save, finished)))
        assertNull(flow.start(first))
        assertNull(flow.start(second.copy(title = TitleId("other"))))
        slot.availability = Pack.Missing
        assertNull(flow.start(second))
        slot.availability = Pack.Ready
        assertEquals(open(next), flow.start(second))
        assertNull(flow.start(second))
        assertEquals(2, slot.writes)
    }

    @Test fun removalDuringOpeningAndWrongWorldLeaveTheBoundaryUntouched() {
        val slot = Slot()
        val flow = slot.flow { slot.availability = Pack.Missing; open(it) }
        flow.finish(Finish(slot.save, finished))
        val saved = slot.save
        assertNull(flow.start(second))
        slot.availability = Pack.Ready
        assertThrows(IllegalStateException::class.java) { slot.flow { open(it).copy(episode = first) }.start(second) }
        assertSame(saved, slot.save)
    }

    @Test fun crossedAndDuplicateFinishesDoNotWrite() {
        val slot = Slot()
        val flow = slot.flow()
        val initial = slot.save
        assertThrows(IllegalArgumentException::class.java) { flow.finish(Finish(fresh(), finished)) }
        assertThrows(IllegalArgumentException::class.java) { flow.finish(Finish(initial, finished.copy(key = second))) }
        flow.finish(Finish(initial, finished))
        assertThrows(IllegalStateException::class.java) { flow.finish(Finish(initial, finished)) }
        assertEquals(1, slot.writes)
    }

    @Test fun corruptOrOutOfOrderRestoreCannotStart() {
        for (candidate in listOf(
            Checkpoint(23, 0, null, emptyList()),
            Checkpoint(23, 0, null, listOf(finished.copy(key = second))),
            Checkpoint(23, 0, Active(first, Journal()), listOf(finished)),
            Checkpoint(23, 0, Active(second.copy(season = SeasonId("other")), Journal()), listOf(finished)),
        )) assertThrows(IllegalArgumentException::class.java) { Slot(candidate).flow() }
    }

    @Test fun ambiguousWriteRetiresWriterUntilFreshRestore() {
        for (committed in listOf(false, true)) {
            val slot = Slot()
            val request = Finish(slot.save, finished)
            val flow = SeasonFlow(slot.save, 2, { Pack.Ready }, ::open) { _, new ->
                if (committed) slot.save = new
                throw IOException("no acknowledgement")
            }
            assertThrows(IOException::class.java) { flow.finish(request) }
            assertThrows(IllegalStateException::class.java) { flow.finish(request) }
            assertThrows(IllegalStateException::class.java) { flow.start(second) }
            assertThrows(IllegalStateException::class.java) { flow.checkpoint }
            val restored = slot.flow()
            if (committed) assertEquals(next, restored.next()) else assertEquals(next, restored.finish(request))
        }
    }

    @Test fun staleWriterAndReentrantSaveCannotAppendTwice() {
        val slot = Slot()
        val stale = slot.flow()
        val request = Finish(slot.save, finished)
        lateinit var flow: SeasonFlow
        flow = SeasonFlow(slot.save, 2, { Pack.Ready }, ::open) { _, new ->
            assertThrows(IllegalStateException::class.java) { flow.finish(request) }
            slot.save = new
        }
        assertEquals(next, flow.finish(request))
        assertThrows(IllegalStateException::class.java) { stale.finish(request) }
        assertEquals(listOf(finished), slot.save.results)
    }

    @Test fun freshJvmReadsCompactedResultAfterWriterHaltsBeforeStart() {
        val file = temp.root.toPath().resolve("slot")
        val child = ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-XX:+UseSerialGC", "-XX:-UsePerfData", "-Xmx64m", "-cp", System.getProperty("java.class.path"),
            CheckpointWriter::class.java.name, file.toString()
        ).inheritIO().start()
        try {
            assertTrue(child.waitFor(15, TimeUnit.SECONDS))
            assertEquals(73, child.exitValue())
        } finally {
            if (child.isAlive) child.destroyForcibly()
        }
        val slot = Slot(CheckpointWriter.read(file))
        assertEquals(23L, slot.save.selection)
        assertEquals(12L, slot.save.revision)
        assertTrue(slot.save.between)
        assertEquals(listOf(finished), slot.save.results)
        slot.availability = Pack.Missing
        val restored = slot.flow()
        assertEquals(Next.None(NoNextReason.PackMissing), restored.next())
        assertNull(restored.start(second))
        slot.availability = Pack.Ready
        assertEquals(next, restored.next())
        assertEquals(open(next), restored.start(second))
        assertNull(restored.start(second))
        assertEquals(1, slot.writes)
    }
}
