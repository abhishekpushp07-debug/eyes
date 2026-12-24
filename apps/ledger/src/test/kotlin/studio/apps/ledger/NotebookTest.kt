package studio.apps.ledger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.apps.ledger.book.Notebook
import studio.apps.ledger.book.NotebookPage
import studio.apps.ledger.page.PageRun

internal class NotebookTest {
    @Test
    fun skipsGapsAndPinsTheWholeRevealedPage() {
        val runs = listOf(PageRun.Text("A "), PageRun.Blank(FIRST), PageRun.LineBreak, PageRun.Text("B"))
        val first = NotebookPage("a", "X", runs, listOf("?"))
        val last = NotebookPage("b", "Y", runs, listOf("word"))
        val book = Notebook(listOf(first, null, last))
        val injected = NotebookPage("missing", "Z", runs, listOf("other"))
        assertThrows(UnsupportedOperationException::class.java) {
            (book.pages as MutableList<NotebookPage<String>>).add(injected)
        }
        assertEquals(listOf(last, first), book.pages)
        val pins = mutableListOf<String>()
        book.pin("a") { pins.add(it.text) }
        book.pin("missing") { pins.add(it.text) }
        assertEquals(listOf("A ?\nB"), pins)
    }

    private companion object {
        const val FIRST = 0
    }
}
