package studio.script.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.script.model.ir.*

class DocumentModelTest {
    private val front = Page(
        listOf(
            Heading(listOf("Form")),
            Para(listOf("First", "Second"), number = "iv"),
            Annotation(listOf("Note"), Hand.HAND_B, "blue"),
            Rule(),
            Field("Name", ""),
        ),
    )
    private val back = Page(listOf(Row(listOf("A", "", "C")), Signature(listOf("S"), Hand.HAND_A), Stamp(listOf("X"))))
    private val doc = Document("f", "typed", listOf(front, back), DocMeta(author = ""), 2)

    @Test fun allKindsHaveStableGlobalAndLocalAddresses() {
        assertEquals(
            listOf(
                DocumentLine(1, 1, 1, 1, "Form"),
                DocumentLine(2, 1, 2, 1, "First"),
                DocumentLine(3, 1, 2, 2, "Second"),
                DocumentLine(4, 1, 3, 1, "Note"),
                DocumentLine(5, 1, 5, 1, "Name\t"),
                DocumentLine(6, 2, 1, 1, "A\t\tC"),
                DocumentLine(7, 2, 2, 1, "S"),
                DocumentLine(8, 2, 3, 1, "X"),
            ),
            doc.indexedLines(),
        )
        assertEquals(4, doc.totalPages)
        assertEquals(doc.indexedLines(), doc.copy(template = "wide", stubPages = 0).indexedLines())
    }

    @Test fun emptyMetadataIsDifferentFromAbsent() {
        assertEquals("", doc.meta.author)
        assertEquals(null, doc.meta.sender)
    }

    @Test fun anAnnotationCannotCrossPagesOrAttachToDecoration() {
        val note = Annotation(listOf("Late"))
        assertThrows(IllegalArgumentException::class.java) { Page(listOf(note)) }
        assertThrows(IllegalArgumentException::class.java) { Page(listOf(Rule(), note)) }
    }

    @Test fun malformedSourcesDoNotAcquireAddresses() {
        assertThrows(IllegalArgumentException::class.java) { Page(listOf(Para(emptyList()))) }
        assertThrows(IllegalArgumentException::class.java) { Row(emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { doc.copy(stubPages = -1) }
        assertThrows(IllegalArgumentException::class.java) { doc.copy(stubPages = Int.MAX_VALUE) }
    }
}
