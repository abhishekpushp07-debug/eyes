package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.Stats
import studio.engine.world.World
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class SaveDumpTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun summaryHasTwelveFieldsAndNeverPrintsDialogue() {
        val fixture = fixture()
        val slot = temporary.newFile().toPath()
        Files.write(slot, SaveCodec.encode(fixture.file))
        val (code, text) = run("save", slot.toString())
        assertEquals(SUCCESS, code)
        val fields =
            text.lineSequence().filter { it.isNotBlank() }.associate {
                it.substringBefore(':') to
                    it.substringAfter(": ")
            }
        assertEquals(KEYS, fields.keys)
        assertEquals("OK", fields["integrity"])
        assertEquals(fixture.file.titleId.value, fields["title"])
        assertEquals(
            fixture.file.current
                ?.opIndex
                .toString(),
            fields["op"],
        )
        assertEquals(fixture.file.current?.structureHash, fields["structureHash"])
        assertFalse(fixture.sentence in text)
        val finished = EpisodeResult(Carry(), Stats(), playSeconds = SECONDS)
        val compact = fixture.file.copy(current = null, season = fixture.file.season.record(finished))
        Files.write(slot, SaveCodec.encode(compact))
        assertTrue("finished: 1=${SECONDS}s" in run("save", slot.toString()).second)
    }

    @Test
    fun replayReportsTheFirstBadInputAndIntegrityFailuresStopBeforeReplay() {
        val fixture = fixture()
        val file = fixture.file
        val slot = temporary.newFile().toPath()

        fun replay() = run("save", slot.toString(), "--against", fixture.directory.toString())
        Files.write(slot, SaveCodec.encode(file))
        val (ok, success) = replay()
        assertEquals(SUCCESS, ok)
        assertTrue("replay: OK" in success)
        val current = checkNotNull(file.current)
        val invalid = current.journal.append(Input.Choose(Int.MAX_VALUE, FIRST))
        val bytes = SaveCodec.encode(file.copy(current = current.copy(journal = invalid)))
        Files.write(slot, bytes)
        val (rejected, summary) = replay()
        assertEquals(CONTENT_ERROR, rejected)
        assertTrue("REJECTED input=${current.journal.inputs.size}" in summary)
        assertFalse(fixture.sentence in summary)
        Files.write(slot, bytes.copyOf(bytes.size.dec()))
        val (bad, failure) = replay()
        assertEquals(CONTENT_ERROR, bad)
        assertEquals("integrity: FAILED", failure.trim())
        assertEquals(USAGE, run("save", slot.toString(), "--against").first)
    }

    private fun fixture(): Fixture {
        val parent = temporary.newFolder().toPath()
        assertEquals(SUCCESS, run("compile", "mini", "--out", parent.toString()).first)
        val directory = parent.resolve("mini")
        val title = checkNotNull(TitlePack.decode(Files.readAllBytes(directory.resolve("title.pack"))).getOrNull())
        val bytes = Files.readAllBytes(directory.resolve("s1/e01.pack"))
        val pack = checkNotNull(PackCodec.V1.decode(bytes).getOrNull())
        val header = pack.header
        val step = Vm.run(pack, World.start(title, pack))
        val input = Input.Choose(checkNotNull(step.world.pending.interaction), FIRST)
        val accepted = checkNotNull(Vm.apply(pack, step.world, input).getOrNull())
        val current =
            CurrentEpisode(
                EpisodeKey(header.title, header.season, header.episode),
                header.contentHash,
                header.structureHash,
                journal = Journal().append(input),
                opIndex = accepted.world.cursor.pc,
            )
        val file = SaveFile(header.title, title.manifest.version, current = current)
        val line =
            pack.ops
                .filterIsInstance<Op.Say>()
                .mapNotNull { it.body as? Body.Text }
                .maxBy { it.text.length }
        return Fixture(directory, file, line.text)
    }

    private fun run(vararg args: String): Pair<Int, String> {
        val output = ByteArrayOutputStream()
        val result = PrintStream(output).use { runCli(arrayOf(*args), Fixtures.repoRoot(), it) }
        return result to output.toString(Charsets.UTF_8)
    }

    private data class Fixture(
        val directory: Path,
        val file: SaveFile,
        val sentence: String,
    )

    private companion object {
        const val FIRST = 0
        const val SECONDS = 37L
        val KEYS =
            setOf(
                "integrity",
                "title",
                "version",
                "episode",
                "op",
                "journal",
                "flags",
                "meters",
                "pins",
                "finished",
                "contentHash",
                "structureHash",
            )
    }
}
