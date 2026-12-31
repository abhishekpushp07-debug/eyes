package studio.script.cli.round

import studio.panel.round.RoundStory
import studio.script.cli.everything
import java.nio.file.Files
import kotlin.io.path.appendText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** How long a paper is and what stands in it is a thing of the evening on which he gets it. */
@Suppress("MagicNumber") // Episodes count from one.
class LaterPaperTest {
    private val practice =
        PracticeRound().apply {
            for (name in listOf("return-gate", "return-slip")) picture("box-back", name, "img/e1", standIn = false)
        }

    /** The one paper lies there from the start, the other comes with a pin of the second evening. */
    private fun lie(papers: Map<String, String>) {
        val rows = StringBuilder("[[folder]]\nid = 'papers'\nname = 'Papers'\n")
        val lengths = StringBuilder()
        for ((id, gate) in papers) {
            rows.append("\n[[file]]\nid = '$id'\nfolder = 'papers'\nname = 'Paper'\nkind = 'document'\n")
            rows.append("date = '29 Feb 2024'\ndoc = '$id'\nvisibleFrom = $gate\n")
            lengths.append("[[paper]]\nfile = '$id'\npages = 212\ncounts = { lamp = 9 }\n")
            val evening = practice.title.resolve(practice.bindings(if ("always" in gate) "e1" else "e2"))
            evening.appendText("\n[[doc]]\nid = '$id'\ntemplate = 'typed'\npages = ['One lamp']\n")
        }
        practice.title.resolve("files.toml").writeText("$rows")
        Files.createDirectories(practice.title.resolve("book")).resolve("finds.toml").writeText("$lengths")
    }

    private fun build(through: Int): String =
        RoundTitle
            .release(practice.title, RoundStory("mini", 1, through))
            .released.folder
            .everything()

    @Test
    fun beforeItsEveningNobodyFindsAPaperInTheListOfLongPapers() {
        lie(mapOf("attic-report" to "'P04'", "gate-report" to "'always'"))
        val first = build(through = 1)
        assertTrue("gate-report" in first, "he has this one")
        assertFalse("attic-report" in first)
        assertEquals(1, Regex("\"pages\":212").findAll(first).count(), "one length, and it is that of his paper")
        val second = build(through = 2)
        assertTrue("attic-report" in second && "gate-report" in second)
    }
}
