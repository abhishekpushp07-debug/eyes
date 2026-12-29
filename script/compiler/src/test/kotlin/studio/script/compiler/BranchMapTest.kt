package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.FlagId
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.BranchMap
import studio.script.compiler.report.BranchPage
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.io.path.readLines
import kotlin.io.path.writeLines
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

@Suppress("MagicNumber")
internal class BranchMapTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun aPassageBehindAFlagNobodySetsAndAFlagNobodyAsksForStandAtTheirLines() {
        val root = temporary.newFolder().toPath()
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/mini")
                .toFile()
                .copyRecursively(root.toFile(), true),
        )
        val script = root.resolve("seasons/s1/e2.story")
        val plain = script.readLines()
        // One question sets either flag and never both.
        script.writeLines(plain.map { it.replace("% IF LOCKED |", "% IF LOCKED+OPEN |") })
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val map = BranchMap.of(checkSeason(source, source.manifest.seasons.single()).episodes)

        val closed = map.roads.single { !it.open }
        assertFalse(closed.taken)
        assertEquals(plain.indexOfFirst { it.startsWith("% IF LOCKED") }.inc(), closed.ref.line)
        assertEquals(2, closed.at.episode)

        val unread = map.flags.filterValues { it.read.isEmpty() }
        assertEquals(setOf(FlagId("LEFT")), unread.keys)
        val first = root.resolve("seasons/s1/e1.story").readLines()
        assertEquals(
            "? What do you do with the receipt?",
            first[
                unread.values
                    .single()
                    .set
                    .single()
                    .line
                    .dec(),
            ],
        )
        assertEquals(2, map.ends.size)
    }

    @Test
    fun thePageHoldsEveryRoadOnceAndNoSentenceUnlessAsked() {
        val source =
            assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/mini")).getOrNull())
        val episodes = checkSeason(source, source.manifest.seasons.single()).episodes
        val plain = BranchPage(episodes).html("Mini <one>")
        System
            .getProperty(
                "studio.pages",
            )?.let { Path.of(it, "mini.html").writeText(BranchPage(episodes, true).html("Mini")) }

        for (road in BranchMap.of(episodes).roads.filterNot { it.taken }) {
            assertEquals(1, Regex("id=\"e${road.at.episode}-${road.at.pc}\"").findAll(plain).count())
        }
        assertEquals(Regex("<details").findAll(plain).count(), Regex("</details>").findAll(plain).count())
        assertContains(plain, "Mini &lt;one&gt;")
        assertFalse(Regex("https?://|<link|src=").containsMatchIn(plain), "it opens without a network")

        val said = episodes.flatMap { it.pack.ops }.mapNotNull { ((it as? Op.Say)?.body as? Body.Text)?.text }
        val asked = episodes.flatMap { it.pack.interactions }.map { it.prompt }
        assertEquals(emptyList(), (said + asked).filter { it.length > 12 && it in plain })
        assertContains(BranchPage(episodes, words = true).html("Mini"), asked.first())
    }
}
