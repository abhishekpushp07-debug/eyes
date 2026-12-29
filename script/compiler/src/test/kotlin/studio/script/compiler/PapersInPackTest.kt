package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Severity
import studio.script.compiler.read.ManifestReader
import studio.script.model.pack.PackCodec
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

internal class PapersInPackTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun anEpisodeHoldsThePapersUpToItselfAndNoWordOfALaterOne() {
        val (first, second) = season(mini()).episodes.map { it.pack }
        assertEquals(listOf("P01", "P02", "P03"), first.pins.map { it.id.value })
        assertEquals(listOf("P01", "P02", "P03", "P04"), second.pins.map { it.id.value })
        val later = second.pins.last()
        assertFalse(later.title in "$first" || later.description in "$first")
    }

    @Test
    fun aNewPaperInALaterEpisodeLeavesAnEarlierOneAsItWas() {
        val root = mini()
        val before = season(root).episodes.map { it.pack }
        val script = root.resolve("seasons/s1/e2.story")
        val paper = "+ P04 |"
        script.writeText(script.readText().replace(paper, "+ P05 | A late note | Nobody signed it.\n$paper"))
        val after = season(root).episodes.map { it.pack }
        assertContentEquals(PackCodec.V1.encode(before.first()), PackCodec.V1.encode(after.first()))
        assertNotEquals(before.last().header.structureHash, after.last().header.structureHash)
    }

    @Test
    fun anAnswerBoundToALaterPaperIsNamedAtItsLine() {
        val root = mini()
        val binding = root.resolve("seasons/s1/e1.bind.toml")
        val target = "time(23:58,23:58)"
        val line =
            binding
                .readText()
                .lineSequence()
                .indexOfFirst { target in it }
                .inc()
        binding.writeText(binding.readText().replace(target, "pin(P04)"))
        val faults = season(root).problems.filter { it.severity == Severity.ERROR }
        assertEquals(line.dec().dec(), faults.single().ref?.line)
        assertContains(faults.single().message, "episode 2")
    }

    private fun mini(): Path {
        val root = temporary.newFolder()
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/mini")
                .toFile()
                .copyRecursively(root, true),
        )
        return root.toPath()
    }

    private fun season(root: Path): CheckedSeason {
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        return checkSeason(source, source.manifest.seasons.single())
    }
}
