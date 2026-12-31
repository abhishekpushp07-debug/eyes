package studio.engine

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase35DocumentsTest {
    private val docs = File("docs/book2").let { if (it.isDirectory) it else File("../docs/book2") }
    private val sheet = blankPlaytestSheet()

    @Test fun filesMatchGeneratedDraft() {
        assertEquals(sheet, File(docs, "playtest-sheet-2.md").readText())
        assertEquals(provisionalPhase35Report(sheet), File(docs, "phase-35-report.md").readText())
    }

    @Test fun sixPagesWithRoomToWrite() {
        val pages = sheet.split("""<div style="page-break-after: always; break-after: page;"></div>""")
        assertEquals(6, pages.size)
        pages.forEachIndexed { index, page ->
            val heading = if (index == 5) "Season" else "Episode ${index + 2}"
            assertEquals("## $heading · ${index + 1} of 6", page.lines().single { it.startsWith("## ") })
            assertEquals(5, page.count { it == '?' })
            assertEquals(10, page.lines().count { "________" in it })
        }
    }

    @Test fun equalPageCountCannotHideMissingEpisode() {
        val swapped = sheet.replace("## Episode 4", "## Episode 3")
        assertEquals(sheet.length, swapped.length)
        assertThrows(IllegalArgumentException::class.java) { provisionalPhase35Report(swapped) }
    }

    @Test fun missingPromptOrSeasonCannotPass() {
        for (bad in listOf(sheet.replaceFirst("Which wait felt wrong?", ""), sheet.substringBefore("## Season"))) {
            assertThrows(IllegalArgumentException::class.java) { provisionalPhase35Report(bad) }
        }
    }

    @Test fun absentEvidenceStaysUnknown() {
        val report = provisionalPhase35Report(sheet)
        assertTrue(report.lineSequence().first().contains("unfilled"))
        assertFalse("GO" in report)
        assertFalse("| 0 |" in report)
        assertEquals((1..3).map { "| Road $it | unknown | unknown | unknown | unknown |" },
            report.lines().filter { it.startsWith("| Road ") && !it.startsWith("| Road |") })
        val ids = report.lines().mapNotNull { it.substringBefore(" | ").removePrefix("| ").toIntOrNull() }
        assertEquals((1..6).toList(), ids)
    }

    @Test fun sparseUnorderedEvidenceKeepsZerosAndEpisodeIdentity() {
        val report = provisionalPhase35Report(sheet, listOf(ChapterEpisode(6, 1, 2, 3, 4), ChapterEpisode(2, calls = 0)))
        assertTrue("| 2 | unknown | unknown | unknown | unknown | 0 | unknown |" in report)
        assertTrue("| 3 | unknown | unknown | unknown | unknown | unknown | unknown |" in report)
        assertTrue("| 6 | unknown | unknown | 1 | 2 | 3 | 4 |" in report)
    }

    @Test fun duplicateOrInvalidChapterRowsFail() {
        assertThrows(IllegalArgumentException::class.java) {
            provisionalPhase35Report(sheet, listOf(ChapterEpisode(2), ChapterEpisode(2, places = 1)))
        }
        for (n in listOf(0, 7)) assertThrows(IllegalArgumentException::class.java) { ChapterEpisode(n) }
        assertThrows(IllegalArgumentException::class.java) { ChapterEpisode(1, papers = -1) }
    }
}
