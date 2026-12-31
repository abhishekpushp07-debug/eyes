package studio.script.compiler.emit

import studio.kernel.SourceRef
import studio.script.compiler.RoundRelease
import studio.script.compiler.report.MissingPage
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the page and the release say of a lack that only the line of the story has. */
@Suppress("MagicNumber") // Lines of a script.
internal class MissingWordsTest {
    @Test
    fun thePageNamesEveryLackAndTheLineThatAsks() {
        val gate = Need(2, "clip", "gate", setOf(Lack.ROW), SourceRef("e2.story", 31))
        val roof = Need(1, "image", "roof", setOf(Lack.WORDS), SourceRef("e1.story", 12))
        val page = MissingPage.of(listOf(roof, gate))
        assertContains(page, "<b>gate</b> no [[film]]<br><small>asked for in e2.story, line 31</small>")
        assertContains(page, "<b>roof</b> no words<br><small>asked for in e1.story, line 12</small>")
        assertContains(page, "<th>ready<th>no [[film]]<th>no words<tr><td>image<td>0 of 1<td><td>1<tr>")
        assertContains(page, "<tr><td>clip<td>0 of 1<td>1<td></table><p><small>No words: nothing to read for")
        assertContains(page, "<p><a href=#e1>Episode 1</a> 1 · <a href=#e2>Episode 2</a> 1")
        val one = MissingPage.of(listOf(gate))
        assertTrue("href=#e2" !in one && "No words:" !in one, one)
    }

    /** Whoever writes "yes" or 1, or the key with a hyphen, means a stand-in. It may not ship as the real one. */
    @Test
    fun onlyAPlainFalseSaysThatAFileIsNoStandIn() {
        val dir = createTempDirectory()
        val folder = Files.createDirectories(dir.resolve("assets/img/e1"))

        fun standIn(line: String): Boolean? {
            folder.resolve("slip.asset.toml").writeText("licence = \"CC0\"\n$line\n")
            val file = AssetFile("assets/img/e1/slip.webp", "image", 1L, "hash", AssetFacts())
            return Missing.records(dir)(file)?.standIn
        }
        for (line in listOf("", "stand_in = false")) assertEquals(false, standIn(line), line)
        val meant = listOf("true", "\"yes\"", "\"true\"", "1").map { "stand_in = $it" }
        for (line in meant + "stand-in = true" + "standin = true") assertEquals(true, standIn(line), line)
    }

    /** The owner says yes to a file. That the phone cannot play it without its row is no matter of the file. */
    @Test
    fun aYesToAStandInIsNoYesToWhatItsLineLacks() {
        val lacks = setOf(Lack.STAND_IN, Lack.ROW, Lack.MOTION)
        val gate = Need(1, "clip", "gate", lacks, SourceRef("e1.story", 7))
        val file = AssetFile("assets/clip/e1/gate.mp4", "clip", 1L, "hash", AssetFacts())
        val yes = RoundRelease(yes = setOf(file.id to file.sha256))
        val said = listOf(gate).stops(yes, listOf(file)).map { it.message }
        assertEquals(listOf(Lack.ROW, Lack.MOTION).map { "${it.says}: clip gate" }, said)
    }
}
