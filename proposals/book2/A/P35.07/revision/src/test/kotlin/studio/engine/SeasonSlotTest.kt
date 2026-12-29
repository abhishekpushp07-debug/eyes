package studio.engine

import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit.SECONDS
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.session.BetweenEpisodes
import studio.engine.session.Next
import studio.engine.session.NoNextReason
import studio.engine.session.SeasonBoundary
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Pack
import studio.engine.session.SeasonSlot
import studio.engine.world.World

internal class SeasonSlotTest {
    @get:Rule val temp = TemporaryFolder()
    private lateinit var disk: RevisionFile
    private val initial = ColdRoads.finish(0)
    private var afterRead: () -> Unit = {}
    private var afterWrite: () -> Unit = {}
    private var writes = 0
    private val slot = SeasonSlot({ disk.load().also { afterRead() } }) {
        disk.install(it)
        writes++
        afterWrite()
    }

    @Before fun seed() {
        disk = RevisionFile(temp.root.toPath())
        disk.install(initial)
    }

    // Each host still believes its own writer is selected.
    private fun restore(beforeOpen: () -> Unit = {}): SeasonBoundary {
        lateinit var current: SeasonBoundary
        current = slot.restore(3, ColdRoads.roster, { current }, { Pack.Ready }) {
            beforeOpen()
            World(it.key, it.carry, it.facts)
        }
        return current
    }

    private fun stale(writer: SeasonBoundary, row: BetweenEpisodes) {
        val main = disk.read("main")
        val backup = disk.read("backup")
        val count = writes
        assertThrows(IllegalStateException::class.java) { row.start(writer) }
        assertThrows(IllegalStateException::class.java) { writer.checkpoint }
        assertNull(row.start(writer))
        assertEquals(count, writes)
        assertArrayEquals(main, disk.read("main"))
        assertArrayEquals(backup, disk.read("backup"))
        assertNull(disk.read("temp"))
    }

    @Test fun identicalRestoresRevokeTheOlderGenerationBeforeAnyRevisionChange() {
        val prior = restore()
        val row = checkNotNull(BetweenEpisodes.observe { prior })
        val current = restore()
        assertNotSame(prior.checkpoint, current.checkpoint)
        assertEquals(prior.checkpoint.revision, current.checkpoint.revision)
        stale(prior, row)
        assertEquals(disk.three, BetweenEpisodes.observe { current }?.start(current)?.episode)
        val active = disk.load()
        assertEquals(4L, active.revision)
        assertEquals(disk.three, active.current?.key)
        val end = current.finish(current.checkpoint, disk.three, disk.third, emptyList(), emptySet())
        assertEquals(Next.None(NoNextReason.SeasonComplete), end.getOrNull())
        val saved = disk.load()
        assertEquals(5L, saved.revision)
        assertTrue(saved.between)
        assertEquals(initial.results, saved.results.take(2))
        assertEquals(disk.third, saved.results.last().result)
        assertEquals(2, writes)
    }

    @Test fun unchangedWriterCannotReplaceAnAdvancedOrForkedSave() {
        for (other in listOf(
            Checkpoint(19, 4, null, initial.results),
            Checkpoint(20, 3, null, initial.results),
            Checkpoint(19, 3, null, disk.history(1)),
            Checkpoint(19, 3, null, disk.history(2)),
        )) {
            disk.install(initial)
            val current = restore()
            val row = checkNotNull(BetweenEpisodes.observe { current })
            disk.install(other)
            stale(current, row)
        }
        assertEquals(0, writes)
    }

    @Test fun interruptedOpeningCannotUndoANewerStart() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val old = restore {
            entered.countDown()
            check(release.await(10, SECONDS))
        }
        val row = checkNotNull(BetweenEpisodes.observe { old })
        val pending = FutureTask { assertThrows(IllegalStateException::class.java) { row.start(old) } }
        Thread(pending).start()
        try {
            assertTrue(entered.await(10, SECONDS))
            val winner = restore()
            assertEquals(disk.three, BetweenEpisodes.observe { winner }?.start(winner)?.episode)
        } finally {
            release.countDown()
        }
        pending.get(10, SECONDS)
        assertThrows(IllegalStateException::class.java) { old.checkpoint }
        assertEquals(1, writes)
        assertEquals(4L, disk.load().revision)
        assertEquals(disk.three, disk.load().current?.key)
    }

    @Test fun reentrantRestoreCannotSplitTheComparisonFromReplacement() {
        val current = restore()
        afterRead = {
            afterRead = {}
            restore()
        }
        stale(current, checkNotNull(BetweenEpisodes.observe { current }))
        val fresh = restore()
        assertEquals(disk.three, BetweenEpisodes.observe { fresh }?.start(fresh)?.episode)
        assertEquals(1, writes)
    }

    @Test fun selectionChangeDuringCommitReadRetiresTheWriter() {
        var selected: SeasonBoundary? = null
        val current = slot.restore(3, ColdRoads.roster, { selected }, { Pack.Ready }) {
            World(it.key, it.carry, it.facts)
        }
        selected = current
        afterRead = { selected = null }
        stale(current, checkNotNull(BetweenEpisodes.observe { selected }))
        assertNull(selected)
    }

    @Test fun compactingRequiresTheSameActiveCheckpoint() {
        val current = restore()
        assertEquals(disk.three, BetweenEpisodes.observe { current }?.start(current)?.episode)
        disk.install(Checkpoint(19, 4, null, initial.results))
        val before = disk.read("main")
        assertThrows(IllegalStateException::class.java) {
            current.finish(current.checkpoint, disk.three, disk.third, emptyList(), emptySet())
        }
        assertArrayEquals(before, disk.read("main"))
        assertEquals(1, writes)
        assertThrows(IllegalStateException::class.java) { current.checkpoint }
    }

    @Test fun lostReplyDoesNotPermitRetryOrFallbackToTheOldBetweenSave() {
        val current = restore()
        val row = checkNotNull(BetweenEpisodes.observe { current })
        afterWrite = { throw IOException("lost reply") }
        assertThrows(IOException::class.java) { row.start(current) }
        assertNull(row.start(current))
        assertThrows(IllegalStateException::class.java) { current.checkpoint }
        assertThrows(IllegalArgumentException::class.java) { restore() }
        assertEquals(4L, disk.load().revision)
        assertEquals(disk.three, disk.load().current?.key)
        assertEquals(1, writes)
    }
}
