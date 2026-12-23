package studio.apps.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.files.doc.DocViewer

class DocViewerTest {
    @Test
    fun lineTargetsUseOneBasedDocumentNumbersAndTextFallbackKeepsOriginalCase() {
        val selection = DocViewer("doc", listOf(List(FIRST_PAGE_LINES) { it.toString() }, listOf("A", "B")))
        assertNull(selection.answer(null) { it })
        assertFalse(selection.select(PAGE, LINE.inc()))
        assertTrue(selection.select(PAGE, LINE))
        assertEquals("doc" to SEVEN, selection.answer({ file, n -> file to n }, null))
        assertEquals("B", selection.answer(null) { it })
        assertNull(selection.answer<String>(null, null))
        assertFalse(selection.select(PAGE.inc(), LINE))
        assertNull(selection.answer(null) { it })
    }

    private companion object {
        const val FIRST_PAGE_LINES = 5
        const val PAGE = 2
        const val LINE = 2
        const val SEVEN = 7
    }
}
