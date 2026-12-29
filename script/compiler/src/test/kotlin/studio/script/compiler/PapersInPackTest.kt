package studio.script.compiler

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Severity
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.pack.StructureHash
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class PapersInPackTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun anEpisodeHoldsThePapersUpToItselfAndNoWordOfALaterOne() {
        val root = mini()
        val folder = root.resolve("seasons/s1")
        val second = folder.resolve("e2.story").readText()
        val third = second.replace("P04 | Eight clicks | A machine is feeding", "P05 | Nine knocks | Nobody is feeding")
        folder.resolve("e3.story").writeText(third.replace("pin P04", "pin P05").replaceFirst(" 2 ", " 3 "))
        val title = root.resolve("title.toml")
        val entry = """  {id="e2", number=2, file="e2.story", name="Renewal"},"""
        title.writeText(title.readText().replace(entry, "$entry\n${entry.replace('2', '3')}"))

        val packs = season(root).episodes.map { it.pack }
        assertEquals(listOf(listOf("P04", "P05"), listOf("P05"), emptyList()), packs.map { it.missing(packs.last()) })
        for ((index, pack) in packs.withIndex()) {
            val later = packs.drop(index.inc()).flatMap { it.pins } - pack.pins.toSet()
            assertEquals(emptyList(), later.filter { it.title in "$pack" || it.description in "$pack" })
        }
    }

    private fun EpisodePack.missing(last: EpisodePack) = (last.pins - pins.toSet()).map { it.id.value }

    @Test
    fun aNewPaperInALaterEpisodeKeepsTheSavesOfAnEarlierOne() {
        val root = mini()
        val before = season(root).episodes.map { it.pack }
        val script = root.resolve("seasons/s1/e2.story")
        val paper = "+ P04 |"
        script.writeText(script.readText().replace(paper, "+ P05 | A late note | Nobody signed it.\n$paper"))
        val after = season(root).episodes.map { it.pack }
        assertEquals(before.first().header.structureHash, after.first().header.structureHash)
        assertNotEquals(before.last().header.structureHash, after.last().header.structureHash)
    }

    /** A save made when every episode still held all of them names the hash of that pack. */
    @Test
    fun anEpisodeRemembersItsHashFromBeforeThePapersWereSplit() {
        val (first, last) = season(mini()).episodes.map { it.pack }
        val then = EpisodePack(first.header, first.ops, first.interactions, first.pages, last.pins)
        assertEquals(StructureHash.of(then), first.formerStructure)
        assertNull(last.formerStructure)
        val table = mapOf("walls" to JsonObject(mapOf("id" to JsonPrimitive("yard"))))
        assertNull(first.withTables(table).formerStructure)
    }

    @Test
    fun aProofIsAnsweredByItsPaperAndNotByItsPlaceInTheList() {
        val episodes = season(mini()).episodes.map { it.pack }
        val proofs = episodes.flatMap { it.interactions }.filter { it.presentation == Presentation.PROOF }
        val options = proofs.flatMap { it.options }.filter { it.pins.isNotEmpty() }
        assertTrue(options.isNotEmpty())
        for (option in options) assertEquals(option.pins.map { Target.Pin(it) }, option.targets)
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
