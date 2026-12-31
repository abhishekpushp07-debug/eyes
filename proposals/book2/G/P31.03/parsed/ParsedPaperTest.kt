package studio.script.compiler

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.DocBindingV2
import studio.script.model.ir.Annotation
import studio.script.model.ir.Document
import studio.script.model.ir.Hand
import studio.script.model.ir.Para

class ParsedPaperTest {
    @get:Rule val folder = TemporaryFolder()

    private fun paper(body: String): Outcome<Document> {
        val file = folder.newFile()
        file.writeText("[[doc]]\nid = 'd'\ntemplate = 'grid'\nstub = 1\n" + body.trimIndent())
        return BindingFile.read(file.toPath()).flatMap {
            it.blocks("doc").single().paper!!.bind(mapOf("grid" to DocBindingV2.Template(columns = 3)))
        }
    }

    @Test fun annotationStaysBetweenParagraphsAfterDecoding() {
        val doc = paper("""
            [doc.meta]
            author = ""
            [[doc.block]]
            kind = "heading"
            words = ["H"]
            [[doc.block]]
            kind = "para"
            number = "auto"
            words = ["a", "b"]
            [[doc.annotation]]
            hand = "hand_a"
            ink = "blue"
            words = ["note"]
            [[doc.block]]
            kind = "para"
            number = "auto"
            words = ["c", "d"]
            [[doc.block]]
            kind = "para"
            number = "auto"
            words = ["e", "f"]
            [[doc.block]]
            kind = "signature"
            page = 2
            words = ["S"]
        """).getOrNull()!!
        val restored = Json.decodeFromString(Document.serializer(), Json.encodeToString(Document.serializer(), doc))
        assertEquals(doc, restored)
        assertEquals(3, restored.totalPages)
        assertEquals("", restored.meta.author)
        val blocks = restored.pages.first().blocks
        assertEquals(List(3) { "auto" }, blocks.filterIsInstance<Para>().map { it.number })
        assertEquals(Annotation(listOf("note"), Hand.HAND_A, "blue"), blocks[2])
        val lines = restored.indexedLines()
        assertEquals((1..9).toList(), lines.map { it.index })
        assertEquals(listOf("H", "a", "b", "note", "c", "d", "e", "f", "S"), lines.map { it.text })
        assertEquals(2, lines.last().page)
    }

    @Test fun wrongWidthPointsToSecondBlock() {
        val issue = paper("""
            [[doc.block]]
            kind = "rule"
            [[doc.block]]
            kind = "row"
            cells = ["a", "b", "c", "d"]
        """).problemsOrEmpty().single()
        assertEquals("BIND_DOC_ROW_CELLS", issue.message)
        assertEquals(7, issue.ref?.line)
    }

    @Test fun unknownFactPointsToItsKey() {
        val issue = paper("""
            [doc.meta]
            author = "A"
            extra = "x"
            [[doc.block]]
            kind = "rule"
        """).problemsOrEmpty().single()
        assertEquals("BIND_DOC_META_KEY", issue.message)
        assertEquals(7, issue.ref?.line)
    }

    @Test fun oneSentenceCannotHideAnotherLine() {
        val issue = paper("""
            [[doc.block]]
            kind = "para"
            words = ["a\nb"]
        """).problemsOrEmpty().single()
        assertEquals("BIND_DOC_WORDS", issue.message)
        assertEquals(5, issue.ref?.line)
    }
}
