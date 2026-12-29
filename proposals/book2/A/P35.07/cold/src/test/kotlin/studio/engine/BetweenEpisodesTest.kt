package studio.engine

import java.io.EOFException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.ColdRoads.member
import studio.engine.ColdRoads.one
import studio.engine.ColdRoads.room
import studio.engine.ColdRoads.roster
import studio.engine.session.BetweenEpisodes
import studio.engine.session.EpisodeHandover
import studio.engine.session.SeasonBoundary
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Pack
import studio.engine.world.World

internal class BetweenEpisodesTest {
    @get:Rule val temp = TemporaryFolder()
    private val three = one.copy(episode = 3)
    private var pack = Pack.Ready
    private var writes = 0

    private fun restore(save: Checkpoint, lookup: () -> Pack = { pack }) =
        SeasonBoundary(save, 3, roster, { lookup() }, { World(it.key, it.carry, it.facts) }) { old, updated ->
            check(old === save && updated.current?.key == three && updated.results == old.results)
            writes++
        }

    @Test fun twoColdSavesOpenFromTheirOwnPriorFactsDespiteIdenticalEndingAndHubRow() {
        val dir = temp.root.toPath()
        val child = ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-XX:+UseSerialGC", "-XX:ActiveProcessorCount=2", "-Xmx96m", "-XX:-UsePerfData",
            "-cp", System.getProperty("java.class.path"), ColdFile::class.java.name, dir.toString(),
        ).inheritIO().start()
        try {
            assertTrue(child.waitFor(30, TimeUnit.SECONDS))
            assertEquals(0, child.exitValue())
        } finally {
            if (child.isAlive) child.destroyForcibly()
        }

        val files = List(2) { dir.resolve("road$it") }
        val saves = files.map(ColdFile::read)
        assertEquals(saves[0].results.last().result, saves[1].results.last().result)
        assertNotEquals(saves[0].results.first().facts, saves[1].results.first().facts)
        val writers = saves.map { save ->
            lateinit var current: SeasonBoundary
            current = BetweenEpisodes.restore(save, 3, roster, { current }, { pack }, {
                World(it.key, it.carry, it.facts)
            }) { old, updated ->
                check(old === save && updated.current?.key == three && updated.results == old.results)
                writes++
            }
            current
        }
        val views = writers.map { writer -> checkNotNull(BetweenEpisodes.observe { writer }) }
        assertEquals(views[0].handover, views[1].handover)
        assertEquals(EpisodeHandover.Available(three), views[0].handover)
        assertEquals(0, writes)
        for (i in 0..1) {
            val expected = if (i == 0) emptyList() else listOf(member)
            val saved = saves[i]
            assertTrue(saved.between)
            assertEquals(19L, saved.selection)
            assertEquals(3L, saved.revision)
            assertEquals(listOf(expected, expected), saved.results.map { it.facts.members.getValue(room) })
            val opened = checkNotNull(views[i].start(writers[i]))
            assertSame(saved.results.last().facts, opened.facts)
            assertEquals(expected, opened.facts.members.getValue(room))
            assertEquals(saved.results.last().result.carry, opened.carried)
            assertNull(views[i].start(writers[i]))
            assertNull(BetweenEpisodes.observe { writers[i] })
        }
        assertEquals(2, writes)

        val crossed = Files.readAllBytes(files[0])
        crossed[crossed.lastIndex] = 1
        val bad = dir.resolve("bad")
        assertThrows(IllegalArgumentException::class.java) { ColdFile.read(Files.write(bad, crossed)) }
        assertThrows(EOFException::class.java) { ColdFile.read(Files.write(bad, crossed.dropLast(1).toByteArray())) }
    }

    @Test fun sameRestoredCheckpointOnAnotherWriterCannotSpendAnOldObservation() {
        val save = ColdRoads.finish(0)
        val writer = restore(save)
        val view = checkNotNull(BetweenEpisodes.observe { writer })
        assertNull(view.start(restore(save)))
        assertNull(view.start(writer))
        val stale = checkNotNull(BetweenEpisodes.observe { writer })
        stale.retire()
        assertNull(stale.start(writer))
        assertEquals(0, writes)
    }

    @Test fun selectionChangeDuringLookupSuppressesTheOldRow() {
        val other = restore(ColdRoads.finish(1))
        lateinit var selected: SeasonBoundary
        selected = restore(ColdRoads.finish(0)) {
            selected = other
            Pack.Ready
        }
        assertNull(BetweenEpisodes.observe { selected })
        val current = checkNotNull(BetweenEpisodes.observe { selected })
        assertEquals(listOf(member), current.start(selected)?.facts?.members?.get(room))
        assertEquals(1, writes)
    }

    @Test fun selectionChangesDuringEitherPackCheckOrOpeningCannotWrite() {
        val save = ColdRoads.finish(1)
        for (swapAt in 1..4) {
            lateinit var selected: SeasonBoundary
            var steps = 0
            fun step() {
                if (++steps == swapAt) selected = restore(save)
            }
            val writer = BetweenEpisodes.restore(save, 3, roster, { selected }, {
                step()
                Pack.Ready
            }, {
                step()
                World(it.key, it.carry, it.facts)
            }) { _, _ -> writes++ }
            selected = writer
            val row = BetweenEpisodes.observe { selected }
            if (swapAt == 1) {
                assertNull(row)
            } else {
                checkNotNull(row)
                assertThrows(IllegalStateException::class.java) { row.start(selected) }
                assertThrows(IllegalStateException::class.java) { writer.checkpoint }
                assertNull(row.start(writer))
            }
            assertSame(save, selected.checkpoint)
            assertEquals(0, writes)
        }
    }

    @Test fun failedLookupOrReinstallRequiresAnotherExplicitObservation() {
        val writer = restore(ColdRoads.finish(1))
        val available = checkNotNull(BetweenEpisodes.observe { writer })
        pack = Pack.Missing
        assertNull(available.start(writer))
        val missing = checkNotNull(BetweenEpisodes.observe { writer })
        assertEquals(EpisodeHandover.PackMissing(three), missing.handover)
        pack = Pack.Ready
        assertNull(missing.start(writer))
        assertNull(available.start(writer))
        assertEquals(0, writes)
        assertEquals(three, BetweenEpisodes.observe { writer }?.start(writer)?.episode)
        assertEquals(1, writes)
    }
}
