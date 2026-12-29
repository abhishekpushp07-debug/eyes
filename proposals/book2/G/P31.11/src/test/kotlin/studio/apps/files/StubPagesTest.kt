package studio.apps.files

import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.doc.*
import studio.script.model.ir.*

class StubPagesTest {
    private val paper = Document("f", "t", List(3) { Page(listOf(Para(listOf("x$it")))) }, DocMeta(), 209)
    private val pages = StubPages(paper, { "[$it]" }) { current, total -> "$current of $total" }

    @Test fun threeShownPagesOfTwoHundredTwelveShareTheMeasuredAddresses() {
        val engine = TemplateEngine(mapOf(
            "t" to TemplateParams("typed", Margins(0, 0, 0, 0), FontRole.SERIF, Numbering.FULL_STOP)
        ), TextHeight { _, _ -> 20 })
        val layout = engine.measure(paper, 120, 1.3f)
        assertEquals(3, pages.shown.size)
        assertEquals(paper.pages, pages.shown)
        assertEquals(pages.shown.size, layout.sheets.size)
        assertEquals(listOf(1, 2, 3), layout.sheets.flatMap { sheet -> sheet.lines.mapNotNull { it.source } })
        assertEquals(212, pages.total)
        assertEquals(StubPages.Stack(209, "[209]"), pages.stack)
        assertEquals("3 of 212", pages.counter(3))
        assertNull(pages.counter(4))
        assertNull(pages.counter(0))
    }

    @Test fun linkedAndEmptyEntriesKeepTheSuppliedOrderAndOnlyOneAction() {
        val visits = mutableListOf<Int>()
        val index = FileIndex(pages, listOf(
            FileIndex.Entry("003", "a", 3),
            FileIndex.Entry("01", "a"),
        ), visits::add)
        assertEquals(listOf("003", "01"), index.rows.map { it.serial })
        assertEquals(listOf("a", "a"), index.rows.map { it.description })
        assertNull(index.rows.last().onClick)
        assertTrue(visits.isEmpty())
        assertTrue(requireNotNull(index.rows.first().onClick).invoke())
        assertEquals(listOf(3), visits)
    }

    @Test fun stubsAndOutOfRangeDestinationsHaveNoAction() {
        val entries = listOf(Int.MIN_VALUE, 0, 4, 212, 213, Int.MAX_VALUE).map { FileIndex.Entry("s", "d", it) }
        val index = FileIndex(pages, entries) { error("unexpected navigation") }
        assertEquals(entries.size, index.rows.size)
        assertTrue(index.rows.all { it.onClick == null })
    }

    @Test fun noHiddenPagesMeansNoStackOrUnneededLexiconCall() {
        val full = StubPages(paper.copy(stubPages = 0), { error("unused") }) { current, total -> "$current/$total" }
        assertNull(full.stack)
        assertEquals("1/3", full.counter(1))
        assertEquals("3/3", full.counter(3))
        assertNull(full.counter(4))
    }

    @Test fun maximumCountStillHasJustThreeShownPagesAndOneLabel() {
        val calls = mutableListOf<Int>()
        val max = StubPages(paper.copy(stubPages = Int.MAX_VALUE - 3), {
            calls.add(it)
            it.toString()
        }) { current, total -> "$current/$total" }
        assertEquals(listOf(Int.MAX_VALUE - 3), calls)
        assertEquals(3, max.shown.size)
        assertEquals("3/${Int.MAX_VALUE}", max.counter(3))
        assertFalse(max.canOpen(Int.MAX_VALUE))
    }

    @Test fun staleIndexCannotNavigateAfterClose() {
        val entries = mutableListOf(FileIndex.Entry("s", "d", 1))
        val visits = mutableListOf<Int>()
        val index = FileIndex(pages, entries, visits::add)
        val action = requireNotNull(index.rows.single().onClick)
        entries.clear()
        assertTrue(action())
        index.close()
        assertFalse(action())
        assertEquals(listOf(1), visits)
    }
}
