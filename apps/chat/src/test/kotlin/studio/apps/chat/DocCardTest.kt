package studio.apps.chat

import studio.apps.chat.media.DocCard
import kotlin.test.Test
import kotlin.test.assertEquals

class DocCardTest {
    private val doc = DocCard("👩🏽‍💻project-notes.txt", PAGES, "Text", "one\ntwo\nthree")

    @Test
    fun middleCutKeepsGraphemesAndExtension() {
        assertEquals("👩🏽‍💻….txt", doc.label(SHORT))
        assertEquals("…", doc.label(MINIMUM))
        assertEquals("", doc.label(EMPTY))
        assertEquals(doc.fileName, doc.label(LONG))
        assertEquals(listOf("one", "two"), doc.preview)
    }

    @Test
    fun opensEitherOneSheetOrOneViewerWithFullName() {
        val calls = mutableListOf<String>()
        doc.open(null, calls::add)
        doc.open({ calls.add(it.fileName) }) { error("unexpected sheet") }
        assertEquals(listOf(doc.fileName, doc.fileName), calls)
    }

    private companion object {
        const val PAGES = 1
        const val SHORT = 6
        const val MINIMUM = 1
        const val EMPTY = 0
        const val LONG = 80
    }
}
