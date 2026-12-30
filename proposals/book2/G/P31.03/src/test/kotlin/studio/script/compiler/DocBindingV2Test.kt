package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.script.compiler.bind.DocBindingV2 as Bind
import studio.script.model.ir.*
import studio.script.model.ir.Annotation

class DocBindingV2Test {
    private val templates = mapOf("base" to Bind.Template(columns = 3), "form" to Bind.Template(fields = true))

    @Test fun nineLinesKeepNumberingAndInkAfterInputReuse() {
        val words = mutableListOf("One", "Two")
        val page = mutableListOf<Block>(Heading(listOf("Heading")))
        repeat(3) { page.add(Para(words, number = "auto")) }
        page.add(Annotation(listOf("Later"), Hand.HAND_A, "blue"))
        page.add(Signature(listOf("Initials")))
        val result = Bind.bind("f", "base", templates, listOf(page), mapOf("author" to ""), 2) as Bind.Bound
        page.clear()
        words.clear()
        val doc = result.document
        assertEquals(9, doc.indexedLines().size)
        assertEquals("", doc.meta.author)
        assertEquals(3, doc.totalPages)
        assertEquals("auto", (doc.pages.single().blocks[3] as Para).number)
        assertEquals("blue", doc.pages.single().blocks[4].ink)
    }

    @Test fun clearedRowCannotBypassANonTableTemplate() {
        val cells = mutableListOf("value")
        val row = Row(cells)
        cells.clear()
        val result = Bind.bind("f", "form", templates, listOf(listOf(row)))
        assertEquals(Bind.Error("BIND_DOC_ROW_CELLS", 1, 1), result)
    }

    @Test fun badRowHasExactLocationAndUnknownKeysDoNotDisappear() {
        val row = Row(listOf("1", "2", "3", "4"))
        val pages = listOf(listOf(Rule()), listOf(Rule(), row))
        assertEquals(Bind.Error("BIND_DOC_ROW_CELLS", 2, 2), Bind.bind("f", "base", templates, pages))
        assertEquals(
            Bind.Error("BIND_DOC_META_KEY"),
            Bind.bind("f", "base", templates, pages, mapOf("unknown" to "")),
        )
    }

    @Test fun emptyFormValueIsLegalOnlyOnADeclaredForm() {
        val pages = listOf(listOf(Field("Name", "")))
        assertEquals(Bind.Error("BIND_DOC_TEMPLATE"), Bind.bind("f", "other", templates, pages))
        assertEquals(Bind.Error("BIND_DOC_FIELD", 1, 1), Bind.bind("f", "base", templates, pages))
        val result = Bind.bind("f", "form", templates, pages) as Bind.Bound
        assertEquals("Name\t", result.document.indexedLines().single().text)
    }

    @Test fun rowCannotHideAnotherLineInsideOneCell() {
        for (separator in listOf("\n", "\r", "\r\n", "\u0085", "\u2028", "\u2029")) {
            val row = Row(listOf("left", "a${separator}b", ""))
            val pages = listOf(listOf(Rule()), listOf(Rule(), row))
            assertEquals(Bind.Error("BIND_DOC_ROW_CELLS", 2, 2), Bind.bind("f", "base", templates, pages))
        }
    }

    @Test fun fieldLabelAndValueMustShareOneLine() {
        for (field in listOf(Field("a\nb", ""), Field("a", "b\rc"))) {
            val pages = listOf(listOf(field))
            assertEquals(Bind.Error("BIND_DOC_FIELD", 1, 1), Bind.bind("f", "form", templates, pages))
        }
    }

    @Test fun badWordsAndDetachedNotesReturnDiagnostics() {
        fun bind(block: Block) = Bind.bind("f", "base", templates, listOf(listOf(block)))
        assertEquals(Bind.Error("BIND_DOC_WORDS", 1, 1), bind(Stamp(listOf(" "))))
        assertEquals(Bind.Error("BIND_DOC_ANNOTATION", 1, 1), bind(Annotation(listOf("Late"))))
    }
}
