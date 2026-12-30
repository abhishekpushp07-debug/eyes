package studio.script.compiler

import studio.kernel.AssetId
import studio.script.model.story.Excerpts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/** From what the writer types to what he reads. */
@Suppress("MagicNumber")
internal class FindRulesTest {
    private fun title(rows: String) =
        FeedTitle(
            Evening("* The lamp flickers.", PAGES),
            files = mapOf("files.toml" to FILES, "book/finds.toml" to rows),
        )

    private fun faults(
        counts: String,
        file: String = "harbour-report",
        pages: Int = 212,
    ): List<String> = title("[[paper]]\nfile = \"$file\"\npages = $pages\ncounts = { $counts }\n").faults

    @Test
    fun theExampleOfThePageIsRight() {
        val title = title(FeedTitle.example("finds"))
        assertEquals(emptyList(), title.faults)
        val paper =
            assertNotNull(assertNotNull(title.season.books.of(Excerpts.TABLE)).value.of(AssetId("harbour-report")))
        assertEquals(listOf(212, 9, 0), listOf(paper.pages, paper.count("North-Gate"), paper.count("ines holm")))
        val packed =
            title.season.books.packed
                .getValue("finds")
                .toString()
                .lowercase()
        assertFalse("north" in packed || "ines" in packed, packed)
    }

    @Test
    fun aNumberIsNeverSmallerThanWhatThePlayerCanCount() {
        fun told(places: String) =
            listOf("book/finds.toml:4 The pages on the phone already hold $places. The whole paper cannot have fewer")
        assertEquals(emptyList(), faults("gate = 4, \"north gate\" = 2, lamp = 0"))
        assertEquals(told("\"gate\" 4 times"), faults("gate = 3"))
        assertEquals(told("\"North Gate\" 2 times"), faults("\"North Gate\" = 1"))
        assertEquals(told("\"boat\" once"), faults("boat = 0"))
        assertEquals(told("\"tap tap\" once"), faults("\"tap tap\" = 0"))
        assertEquals(told("\"gate\" 4 times and \"boat\" once"), faults("gate = 3, lamp = 0, boat = 0"))
    }

    @Test
    fun aFatherIsNoHusband() {
        assertEquals(emptyList(), faults("\"पति\" = 0"))
        assertEquals(1, faults("\"पति\" = 0, \"पिता\" = 0").size, "They are two words, and one number is wrong")
        assertEquals(1, faults("\"पिता\" = 0").size)
    }

    @Test
    fun oneWordHasOneNumber() {
        assertEquals(
            listOf("book/finds.toml:4 \"North Gate\" and \"north-gate\" are one word. Keep one number"),
            faults("\"North Gate\" = 3, lamp = 1, \"north-gate\" = 9"),
        )
    }

    @Test
    fun aBlockIsOnlyForALongPaper() {
        assertEquals(
            listOf("book/finds.toml:2 'harbor-report' is not a document of files.toml. Did you mean 'harbour-report'?"),
            faults("", file = "harbor-report"),
        )
        assertEquals(
            listOf("book/finds.toml:2 'gate-log' is not a document of files.toml. Did you mean 'harbour-report'?"),
            faults("", file = "gate-log"),
        )
        val whole = "Write how long the whole paper is. If that is all of it, take the block out"
        assertEquals(
            listOf("book/finds.toml:3 The phone shows 2 pages. $whole"),
            faults("", pages = 2),
        )
        val one = PAGES.replace("\", \"gate open", " gate open")
        val files =
            mapOf(
                "files.toml" to FILES,
                "book/finds.toml" to "[[paper]]\nfile = \"harbour-report\"\npages = 1\n",
            )
        val single = FeedTitle(Evening("* The lamp flickers.", one), files = files)
        assertEquals(listOf("book/finds.toml:3 The phone shows 1 page. $whole"), single.faults)
        val block = "[[paper]]\nfile = \"harbour-report\"\npages = 212\n"
        assertEquals(
            listOf("book/finds.toml:5 'harbour-report' has a block already"),
            title(block + block).faults,
        )
    }

    private companion object {
        const val PAGES = """
[[doc]]
id = "report-pages"
template = "typed"
pages = ["The north gate was shut. A boat waited.\nNobody saw the north", "gate open. The gates are old, says the gatekeeper. Tap, tap, tap. पिता"]
[[log]]
id = "report-pages"
rows = [{ time = "12:30", text = "Shut" }]
"""
        const val FILES = """
[[folder]]
id = "papers"
name = "Papers"
[[file]]
id = "harbour-report"
folder = "papers"
name = "Harbour report"
kind = "document"
date = "1 Mar 2031"
doc = "report-pages"
visibleFrom = "always"
[[file]]
id = "gate-log"
folder = "papers"
name = "Gate log"
kind = "log"
date = "1 Mar 2031"
log = "report-pages"
visibleFrom = "always"
"""
    }
}
